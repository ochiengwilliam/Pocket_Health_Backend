package com.Pocket_Health.Pocket_Health.call;

public enum RoomRole {
    PATIENT, PROVIDER;

    public RoomRole other() { return this == PATIENT ? PROVIDER : PATIENT; }

    public String json() { return name().toLowerCase(java.util.Locale.ROOT); }
}
