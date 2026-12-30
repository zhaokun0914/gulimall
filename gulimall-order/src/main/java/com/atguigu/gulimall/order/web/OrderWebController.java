package com.atguigu.gulimall.order.web;

import com.atguigu.common.exception.NoStockException;
import com.atguigu.gulimall.order.service.OrderService;
import com.atguigu.gulimall.order.vo.OrderConfirmVo;
import com.atguigu.gulimall.order.vo.OrderSubmitVo;
import com.atguigu.gulimall.order.vo.SubmitOrderResponseVo;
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
    @PostMapping({"/submitOrder"})
    public String submitOrder(OrderSubmitVo vo, Model model, RedirectAttributes redirectAttributes) {
        try {
            SubmitOrderResponseVo responseVo = orderService.submitOrder(vo);
            if (responseVo.getCode() == 0) {
                // 下单成功，跳转收银页
                model.addAttribute("submitOrderResp", responseVo);
                return "pay";
            } else {
                // 下单失败，回到订单确认页并提示原因
                String msg = "下单失败;";
                switch (responseVo.getCode()) {
                    case 1:
                        msg += "防重令牌校验失败";
                        break;
                    case 2:
                        msg += "商品价格发生变化，请确认后再次提交";
                        break;
                    case 3:
                        msg += "商品库存不足";
                        break;
                    default:
                        break;
                }
                redirectAttributes.addFlashAttribute("msg", msg);
                return "redirect:http://order.gulimall.com/toTrade";
            }
        } catch (NoStockException e) {
            // 库存锁定失败，订单事务已回滚，回到确认页提示用户
            log.error("订单提交失败：{}", e.getMessage());
            redirectAttributes.addFlashAttribute("msg", "商品库存不足，下单失败");
            return "redirect:http://order.gulimall.com/toTrade";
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
