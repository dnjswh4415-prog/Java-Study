import {createContext, useContext, useEffect, useState} from "react";

// One cache per mounted app. Neither playback nor learner input is written to storage.
export const TraceSession = createContext<Map<string, unknown> | null>(null);

export function useTraceState<T>(key: string, initial: T) {
  const cache = useContext(TraceSession);
  const [value, setValue] = useState<T>(() => cache?.has(key) ? cache.get(key) as T : initial);
  useEffect(() => { cache?.set(key, value); }, [cache, key, value]);
  return [value, setValue] as const;
}
