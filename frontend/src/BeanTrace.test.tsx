import {it,expect} from "vitest";
import {render,screen,fireEvent} from "@testing-library/react";
import {BeanTrace} from "./BeanTrace";

it("reveals startup, runner and teardown in order and resets predictions",()=>{
  const {container}=render(<BeanTrace/>);
  for (const event of ["OrderService(Gateway)","@PostConstruct","ApplicationStartedEvent",
    "ApplicationRunner.run","ApplicationReadyEvent","ContextClosedEvent","@PreDestroy"]){
    fireEvent.click(screen.getByRole("button",{name:event}));
    expect(screen.getByRole("status")).toHaveTextContent("일치");
    fireEvent.click(screen.getByText("다음 빈 단계"));
    expect(container.querySelector('[aria-current="step"]')?.textContent).toEqual(event);
    expect(screen.queryByRole("status")).toBeNull();
  }
  expect(screen.getByText("다음 빈 단계")).toBeDisabled();
  fireEvent.click(screen.getByText("빈 관찰 초기화"));
  expect(screen.getAllByRole("listitem")).toHaveLength(1);
});
