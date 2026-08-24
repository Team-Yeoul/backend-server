package com.example.metame_backend.global.security;

public final class RedisKeyConstants {

    public static final String REFRESH_TOKEN_PREFIX = "RT:";
    public static final String BLACKLIST_PREFIX = "BL:";
    public static final String PASSWORD_RESET_PREFIX = "PR:";
    public static final String LOGIN_FAIL_PREFIX = "LF:";
    public static final String PASSWORD_RESET_ATTEMPT_PREFIX = "PRA:";
    public static final String PASSWORD_RESET_REQUEST_PREFIX = "PRQ:";

    private RedisKeyConstants() {}
}
