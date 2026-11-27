import { useCallback, useEffect, useRef, useState } from "react";

/**
 * Loads data with `fn` whenever `deps` change. Optional `pollMs` refreshes it in the background
 * (used for the live dashboard and slot map). Returns { data, error, loading, reload, setData }.
 */
export function useApi(fn, deps = [], { pollMs } = {}) {
  const [data, setData] = useState(null);
  const [error, setError] = useState(null);
  const [loading, setLoading] = useState(true);
  const fnRef = useRef(fn);
  fnRef.current = fn;

  const load = useCallback(async (silent = false) => {
    if (!silent) setLoading(true);
    try {
      const result = await fnRef.current();
      setData(result);
      setError(null);
    } catch (e) {
      setError(e);
    } finally {
      if (!silent) setLoading(false);
    }
  }, []);

  useEffect(() => {
    load();
    // eslint-disable-next-line react-hooks/exhaustive-deps
  }, deps);

  useEffect(() => {
    if (!pollMs) return undefined;
    const id = setInterval(() => {
      if (document.visibilityState === "visible") load(true);
    }, pollMs);
    return () => clearInterval(id);
  }, [pollMs, load]);

  return { data, error, loading, reload: load, setData };
}
