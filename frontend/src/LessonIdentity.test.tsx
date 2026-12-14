import {render} from "@testing-library/react";
import {expect,it,vi} from "vitest";
import {JavaDepth} from "./JavaDepth";

it("keeps visualization, collection and transfer sections distinct on rerender",()=>{
  const errors=vi.spyOn(console,"error");
  try {
    const {rerender}=render(<JavaDepth lessonId="deep-collections" sourceUrl="#"/>);
    rerender(<JavaDepth lessonId="deep-collections" sourceUrl="#"/>);
    expect(errors.mock.calls.filter(([message])=>String(message).includes("same key"))).toEqual([]);
  } finally {
    errors.mockRestore();
  }
});
