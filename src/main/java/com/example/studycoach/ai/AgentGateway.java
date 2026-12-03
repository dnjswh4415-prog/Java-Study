package com.example.studycoach.ai;

/** Provider-neutral contract; only GPT and Claude implementations are registered. */
public interface AgentGateway {
    boolean ready();
    String respond(String instructions, String prompt);
}
