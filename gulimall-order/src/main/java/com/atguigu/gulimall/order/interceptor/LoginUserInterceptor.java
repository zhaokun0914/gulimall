package com.atguigu.gulimall.order.interceptor;

import com.atguigu.common.constant.AuthServerConstant;
import com.atguigu.common.vo.MemberRespVo;
import org.springframework.stereotype.Component;
import org.springframework.web.servlet.HandlerInterceptor;

import javax.servlet.http.HttpServletRequest;
import javax.servlet.http.HttpServletResponse;
import javax.servlet.http.HttpSession;

/**
 * 登录拦截器：未登录的用户不能进入订单服务。
 * 已登录时把会员信息放入 ThreadLocal，供后续 Controller / Service 获取当前用户。
 */
@Component
public class LoginUserInterceptor implements HandlerInterceptor {

    public static ThreadLocal<MemberRespVo> loginUser = new ThreadLocal<>();

    @Override
    public boolean preHandle(HttpServletRequest request, HttpServletResponse response, Object handler) throws Exception {
        // 从共享的 Spring Session 中获取登录用户
        HttpSession session = request.getSession();
        MemberRespVo member = (MemberRespVo) session.getAttribute(AuthServerConstant.LOGIN_USER);
        if (member != null) {
            loginUser.set(member);
            return true;
        }
        // 未登录：记录提示信息并跳转认证中心登录页
        session.setAttribute("msg", "请先登录");
        response.sendRedirect("http://auth.gulimall.com/login.html");
        return false;
    }

    @Override
    public void afterCompletion(HttpServletRequest request, HttpServletResponse response, Object handler,
                                Exception ex) {
        // 请求结束清理 ThreadLocal，避免线程复用导致用户信息串用
        loginUser.remove();
    }
}
