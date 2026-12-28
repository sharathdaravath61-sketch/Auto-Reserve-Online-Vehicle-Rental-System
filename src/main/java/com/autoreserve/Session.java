package com.autoreserve;

/** Data kept on the server for one browser. */
public class Session {
    final String csrf = PasswordUtil.token();
    Integer userId;
    String name;
    String role;
    String message; // shown once on the next page
}
