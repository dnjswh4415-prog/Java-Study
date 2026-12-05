package com.example.commerce;
import jakarta.servlet.FilterChain;
import jakarta.servlet.ServletException;
import jakarta.servlet.http.*;
import org.springframework.web.filter.OncePerRequestFilter;
import java.io.IOException;
import java.time.Clock;
import java.util.*;
/** Loopback-only educational API; coarse limits are not distributed production abuse protection. */
final class LabBoundaryFilter extends OncePerRequestFilter{
 private final Clock clock;private final Map<String,Window> windows=new HashMap<>();
 private static final Map<String,Integer> LIMITS=Map.of("/api/auth/login",60,"/api/auth/register",30,"/api/auth/refresh",60);
 LabBoundaryFilter(Clock clock){this.clock=clock;}
 private record Window(long minute,int count){}
 synchronized boolean allow(String path){
  var limit=LIMITS.get(path);if(limit==null)return true;
  long minute=clock.millis()/60_000;var w=windows.get(path);int count=w==null||w.minute()!=minute?0:w.count();
  if(count>=limit)return false;
  windows.put(path,new Window(minute,count+1));return true;
 }
 @Override protected void doFilterInternal(HttpServletRequest req,HttpServletResponse res,FilterChain chain)throws IOException,ServletException{
  String addr=req.getRemoteAddr();
  if(!Set.of("127.0.0.1","::1","0:0:0:0:0:0:0:1").contains(addr)){res.setStatus(403);return;}
  // This is a declared-length guard, not a universal streaming-body quota.
  if(req.getContentLengthLong()>16_384){res.setStatus(413);return;}
  String path=req.getRequestURI().substring(req.getContextPath().length());
  if("POST".equals(req.getMethod())&&!allow(path)){res.setStatus(429);res.setHeader("Retry-After","60");return;}
  chain.doFilter(req,res);
 }
}
