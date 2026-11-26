package com.rioagent.app;

/** Shared agent state. Written by services, read by the UI. */
public final class AgentState {
    public static volatile boolean running = false;
    public static volatile String status = "متوقف";
    public static volatile String detail = "";
    private AgentState() {}
}
