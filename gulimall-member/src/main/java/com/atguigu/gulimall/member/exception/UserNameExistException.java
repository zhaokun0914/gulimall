package com.atguigu.gulimall.member.exception;

/**
 * 用户名已存在异常。
 */
public class UserNameExistException extends RuntimeException {

    public UserNameExistException() {
        super("用户名存在");
    }

}
