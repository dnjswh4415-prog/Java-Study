import { describe, it, expect, vi, afterEach } from "vitest";
import {
  api,
  readRecovery,
  saveRecovery,
  clearRecovery,
  cacheKey,
} from "./api";
afterEach(() => vi.restoreAllMocks());
describe("safe API and local recovery", () => {
  it("persists code and base revision per task", () => {
    saveRecovery(1101, { code: "<script>local only</script>", revision: 3 });
    expect(readRecovery(1101)).toEqual({
      code: "<script>local only</script>",
      revision: 3,
    });
    expect(readRecovery(1102)).toBeNull();
    clearRecovery(1101);
    expect(readRecovery(1101)).toBeNull();
  });
  it("ignores malformed browser records", () => {
    localStorage.setItem(cacheKey(1), "not json");
    expect(readRecovery(1)).toBeNull();
    localStorage.setItem(
      cacheKey(1),
      JSON.stringify({ code: 3, revision: -1 }),
    );
    expect(readRecovery(1)).toBeNull();
  });
  it("handles storage quota", () => {
    vi.spyOn(Storage.prototype, "setItem").mockImplementation(() => {
      throw new Error("quota");
    });
    expect(saveRecovery(1, { code: "main", revision: 1 })).toBe(false);
  });
  it("does not interpret conflict as saved", async () => {
    vi.stubGlobal(
      "fetch",
      vi.fn().mockResolvedValue(new Response("", { status: 409 })),
    );
    await expect(
      api("/drafts/1", "PUT", { code: "x", revision: 1 }),
    ).rejects.toThrow("다른 탭");
  });
  it("does not interpret infrastructure failure as incorrect code", async () => {
    vi.stubGlobal(
      "fetch",
      vi.fn().mockResolvedValue(new Response("", { status: 503 })),
    );
    await expect(api("/tasks/1/submit", "POST", { code: "x" })).rejects.toThrow(
      "Docker",
    );
  });
  it("accepts empty successful progress response", async () => {
    vi.stubGlobal(
      "fetch",
      vi.fn().mockResolvedValue(new Response("", { status: 200 })),
    );
    await expect(api("/progress/example", "PUT")).resolves.toBeUndefined();
  });
  it("uses same-origin JSON API", async () => {
    const fetch = vi
      .fn()
      .mockResolvedValue(new Response('{"revision":2}', { status: 200 }));
    vi.stubGlobal("fetch", fetch);
    await api("/drafts/1", "PUT", { code: "source", revision: 1 });
    expect(fetch).toHaveBeenCalledWith(
      "/api/workbench/drafts/1",
      expect.objectContaining({
        method: "PUT",
        body: '{"code":"source","revision":1}',
      }),
    );
  });
});
