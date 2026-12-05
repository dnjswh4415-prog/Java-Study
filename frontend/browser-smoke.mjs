// Exercise the built React app in real Chromium, without starting a web server.
// API is deliberately mocked here; Java API and Docker are tested separately.
import { chromium } from "playwright";
import { readFile, mkdir } from "node:fs/promises";
import path from "node:path";
const catalog = JSON.parse(
  await readFile("../src/main/resources/workbench/catalog.json", "utf8"),
);
const root = path.resolve("../target/classes/static");
await mkdir("../target/browser-check", { recursive: true });
const browser = await chromium.launch({ headless: true });
try {
  const page = await browser.newPage({
    viewport: { width: 1440, height: 1000 },
  });
  const errors = [];
  page.on("pageerror", (e) => errors.push(e.message));
  await page.route("http://workbench.test/**", async (route) => {
    const url = new URL(route.request().url());
    if (url.pathname.startsWith("/api/workbench/")) {
      const data = url.pathname.endsWith("/catalog")
        ? catalog
        : url.pathname.includes("/drafts/")
          ? { code: catalog.tasks[0].starter, revision: 0 }
          : url.pathname.endsWith("/status")
            ? { enabled: false }
            : [];
      return route.fulfill({
        contentType: "application/json",
        body: JSON.stringify(data),
      });
    }
    const name = url.pathname.endsWith("/")
      ? url.pathname + "index.html"
      : url.pathname;
    const file = path.resolve(root, "." + name);
    if (!file.startsWith(root + path.sep))
      return route.fulfill({ status: 404 });
    try {
      return await route.fulfill({
        body: await readFile(file),
        contentType: file.endsWith(".js")
          ? "text/javascript"
          : file.endsWith(".css")
            ? "text/css"
            : "text/html",
      });
    } catch {
      return route.fulfill({ status: 404 });
    }
  });
  await page.goto("http://workbench.test/learn/#/books");
  await page.getByRole("searchbox").fill("equals");
  await page
    .getByRole("heading", { name: "문자열: 같은 객체와 같은 값", exact: true })
    .waitFor();
  await page.goto("http://workbench.test/learn/#/practice/1101");
  const editor = page.locator(".cm-content");
  await editor.waitFor();
  await editor.click();
  await page.keyboard.press("ControlOrMeta+A");
  await page.keyboard.type("public class Main { /* KEEP_MY_CODE */ }");
  await page
    .getByRole("button", { name: "개념 다시 읽기", exact: true })
    .click();
  await page
    .getByRole("heading", { name: "==와 equals()는 묻는 것이 다릅니다" })
    .waitFor();
  if (!(await editor.innerText()).includes("KEEP_MY_CODE"))
    throw Error("Code lost while opening concept");
  await page.getByRole("button", { name: "막혔어요", exact: true }).click();
  await page.getByRole("button", { name: "다음 힌트 보기" }).click();
  if ((await page.locator(".problem-panel ol li").count()) !== 1)
    throw Error("Staged hint did not reveal exactly one item");
  if (!(await editor.innerText()).includes("KEEP_MY_CODE"))
    throw Error("Code lost while opening help");
  if (
    !(await page.getByRole("button", { name: "전체 테스트 제출" }).isDisabled())
  )
    throw Error("Disabled grader allows submit");
  await page.screenshot({
    path: "../target/browser-check/workspace-desktop.png",
    fullPage: true,
  });
  await page.reload();
  await editor.waitFor();
  if (!(await editor.innerText()).includes("KEEP_MY_CODE"))
    throw Error("Browser recovery lost code");
  await page.setViewportSize({ width: 390, height: 844 });
  await page.goto("http://workbench.test/learn/#/books");
  await page.getByRole("searchbox").waitFor();
  if (
    await page.evaluate(
      () => document.documentElement.scrollWidth > innerWidth + 1,
    )
  )
    throw Error("Mobile page overflows horizontally");
  await page.screenshot({
    path: "../target/browser-check/books-mobile.png",
    fullPage: true,
  });
  if (errors.length) throw Error(errors.join("\n"));
  console.log(
    "Chromium: built app search, real editor retention, staged hint, disabled grader, reload recovery and mobile overflow checks passed. API responses mocked.",
  );
} finally {
  await browser.close();
}
