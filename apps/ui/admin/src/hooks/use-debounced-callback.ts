import {useCallback, useEffect, useRef} from "react";

/**
 * Returns a function that calls the latest callback once the calls stop for the given delay.
 */
export function useDebouncedCallback<T extends unknown[]>(callback: (...args: T) => void, delay = 300) {
  const timer = useRef<ReturnType<typeof setTimeout> | undefined>(undefined);
  const latest = useRef(callback);

  useEffect(() => {
    latest.current = callback;
  });

  useEffect(() => () => clearTimeout(timer.current), []);

  return useCallback(
    (...args: T) => {
      clearTimeout(timer.current);
      timer.current = setTimeout(() => latest.current(...args), delay);
    },
    [delay]
  );
}
