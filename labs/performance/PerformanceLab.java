import java.lang.management.*;
import java.util.*;
import java.util.concurrent.*;
import java.util.concurrent.atomic.*;

/** Fixed trusted workload. Run in a separate Java 21 JVM with a small heap. */
public class PerformanceLab {
 static volatile int sink;
 static volatile Object retained;
 record Gc(long count,long ms){}
 static Gc gc(){
  long n=0,t=0;
  for(var b:ManagementFactory.getGarbageCollectorMXBeans()){
   long c=b.getCollectionCount(),m=b.getCollectionTime();
   if(c<0||m<0)return new Gc(-1,-1);
   n+=c;t+=m;
  }
  return new Gc(n,t);
 }
 static long heap(){return ManagementFactory.getMemoryMXBean().getHeapMemoryUsage().getUsed();}
 static long diff(long a,long b){return a<0||b<0?-1:b-a;}
 static String quote(String s){return "\""+s.replace("\\","\\\\").replace("\"","\\\"")+"\"";}
 static String gcRun(int allocations){
  Gc before=gc();long heapBefore=heap(),start=System.nanoTime();
  byte[][] ring=new byte[32][];
  retained=ring;
  for(int i=0;i<allocations;i++){byte[] x=new byte[256*1024];x[0]=(byte)i;ring[i%ring.length]=x;sink+=x[0];}
  long ns=System.nanoTime()-start,heapAfter=heap();Gc after=gc();
  retained=null;
  String names=ManagementFactory.getGarbageCollectorMXBeans().stream().map(GarbageCollectorMXBean::getName).map(PerformanceLab::quote).reduce((a,b)->a+","+b).orElse("");
  return "{\"collectors\":["+names+"],\"allocatedBytes\":"+((long)allocations*256*1024)+",\"heapBeforeBytes\":"+heapBefore+",\"heapAfterBytes\":"+heapAfter+",\"collections\":"+diff(before.count(),after.count())+",\"collectionTimeMs\":"+diff(before.ms(),after.ms())+",\"elapsedMs\":"+ns/1_000_000+"}";
 }
 static String load(boolean virtual,int n)throws Exception{
  var lat=new long[n];var limit=new Semaphore(32);var count=new AtomicInteger();var max=new AtomicInteger();var active=new AtomicInteger();
  long start=System.nanoTime();
  try(var pool=virtual?Executors.newVirtualThreadPerTaskExecutor():Executors.newFixedThreadPool(32)){
   var fs=new ArrayList<Future<?>>(n);
   for(int i=0;i<n;i++){final int j=i;long queued=System.nanoTime();
    fs.add(pool.submit(()->{try{limit.acquire();try{int a=active.incrementAndGet();max.accumulateAndGet(a,Math::max);
     Thread.sleep(2);count.incrementAndGet();
    }finally{active.decrementAndGet();limit.release();}
    lat[j]=System.nanoTime()-queued;
    }catch(InterruptedException e){Thread.currentThread().interrupt();throw new IllegalStateException(e);}}));}
   for(var f:fs)f.get(30,TimeUnit.SECONDS);
  }
  long ns=System.nanoTime()-start;Arrays.sort(lat);
  if(count.get()!=n||max.get()>32)throw new IllegalStateException("workload invariant failed");
  return "{\"mode\":\""+(virtual?"virtual":"platform")+"\",\"tasks\":"+n+",\"completed\":"+count.get()+",\"maxActive\":"+max.get()+",\"elapsedMs\":"+ns/1_000_000+",\"p50Micros\":"+percentile(lat,.5)/1000+",\"p95Micros\":"+percentile(lat,.95)/1000+",\"p99Micros\":"+percentile(lat,.99)/1000+"}";
 }
 static long percentile(long[] values,double p){return values[Math.max(0,(int)Math.ceil(p*values.length)-1)];}
 public static void main(String[] args)throws Exception{
  int n=args.length==0?5000:Integer.parseInt(args[0]);
  if(n<100||n>20000)throw new IllegalArgumentException("100..20000 tasks");
  if(Runtime.version().feature()!=21)throw new IllegalStateException("Java 21 required");
  // Fixed small allocation workload; no forced System.gc().
  System.out.println("{\"schema\":\"performance-lab-v1\",\"java\":"+quote(Runtime.version().toString())+",\"processors\":"+Runtime.getRuntime().availableProcessors()+",\"heapMaxBytes\":"+Runtime.getRuntime().maxMemory()+",\"gc\":"+gcRun(1536)+",\"load\":["+load(false,n)+","+load(true,n)+"]}");
 }
}
