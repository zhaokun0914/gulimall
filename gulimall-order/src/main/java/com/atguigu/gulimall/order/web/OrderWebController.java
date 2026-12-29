package com.atguigu.gulimall.order.web;

import com.atguigu.gulimall.order.entity.OrderEntity;
import com.atguigu.gulimall.order.service.OrderService;
import com.atguigu.gulimall.order.vo.OrderConfirmVo;
import com.atguigu.gulimall.order.vo.OrderSubmitVo;
import lombok.extern.slf4j.Slf4j;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.stereotype.Controller;
import org.springframework.ui.Model;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.servlet.mvc.support.RedirectAttributes;

/**
 * 订单服务门户页面控制器
 */
@Slf4j
@Controller
public class OrderWebController {

    @Autowired
    private OrderService orderService;

    /**
     * 跳转到订单确认（结算）页
     */
    @GetMapping("/toTrade")
    public String toTrade(Model model) {
        OrderConfirmVo confirmVo = orderService.confirmOrder();
        model.addAttribute("confirmOrder", confirmVo);
        return "confirm";
    }

    /**
     * 提交订单：校验令牌、保存订单与订单项后跳转收银页
     */
    @PostMapping("/submit")
    public String submitOrder(OrderSubmitVo vo, Model model, RedirectAttributes redirectAttributes) {
        try {
            OrderEntity order = orderService.submitOrder(vo);
            model.addAttribute("order", order);
            return "pay";
        } catch (Exception e) {
            log.error("订单提交失败", e);
            redirectAttributes.addFlashAttribute("msg", e.getMessage());
            return "redirect:http://order.gulimall.com/toTrade";
        }
    }

    /**
     * 通用页面映射：/list.html、/detail.html、/pay.html 等直接返回对应模板
     */
    @GetMapping("/{page}.html")
    public String page(@PathVariable("page") String page) {
        return page;
    }
}
