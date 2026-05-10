package com.spchat.model;

/**
 * 登录响应模型
 */
public class LoginResponse {

    private String token;
    private String username;
    private String message;
    private boolean success;

    public LoginResponse() {
    }

    public LoginResponse(String token, String username, String message, boolean success) {
        this.token = token;
        this.username = username;
        this.message = message;
        this.success = success;
    }

    public static LoginResponse success(String token, String username) {
        return new LoginResponse(token, username, "登录成功", true);
    }

    public static LoginResponse failure(String message) {
        return new LoginResponse(null, null, message, false);
    }

    public String getToken() {
        return token;
    }

    public void setToken(String token) {
        this.token = token;
    }

    public String getUsername() {
        return username;
    }

    public void setUsername(String username) {
        this.username = username;
    }

    public String getMessage() {
        return message;
    }

    public void setMessage(String message) {
        this.message = message;
    }

    public boolean isSuccess() {
        return success;
    }

    public void setSuccess(boolean success) {
        this.success = success;
    }
}
