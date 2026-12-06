package com.chmsts.exception;

import jakarta.servlet.http.HttpServletRequest;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.http.HttpStatus;
import org.springframework.ui.Model;
import org.springframework.web.bind.MissingServletRequestParameterException;
import org.springframework.web.bind.annotation.ControllerAdvice;
import org.springframework.web.bind.annotation.ExceptionHandler;
import org.springframework.web.bind.annotation.ResponseStatus;
import org.springframework.web.method.annotation.MethodArgumentTypeMismatchException;
import org.springframework.web.servlet.mvc.support.RedirectAttributes;
import org.springframework.web.servlet.resource.NoResourceFoundException;

/**
 * 全局异常处理：
 * <ul>
 *   <li>业务规则冲突 → 回到来源页面并显示中文原因（或渲染业务错误页）；</li>
 *   <li>请求参数缺失/格式错误 → 友好提示，不抛 500；</li>
 *   <li>路径不存在 → 404 页面；</li>
 *   <li>未预期异常 → 500 错误页（日志保留堆栈）。</li>
 * </ul>
 */
@ControllerAdvice
public class GlobalExceptionHandler {

    private static final Logger log = LoggerFactory.getLogger(GlobalExceptionHandler.class);

    @ExceptionHandler({BusinessException.class})
    public String handleBusiness(Exception ex, HttpServletRequest request, Model model,
                                 RedirectAttributes redirectAttributes) {
        log.warn("业务异常 [{}] {}：{}", request.getMethod(), request.getRequestURI(), ex.getMessage());
        return backWithMessage(ex.getMessage(), request, model, redirectAttributes);
    }

    /** 目标实体不存在：按 404 处理，比"业务错误"更准确 */
    @ExceptionHandler(ResourceNotFoundException.class)
    @ResponseStatus(HttpStatus.NOT_FOUND)
    public String handleResourceNotFound(ResourceNotFoundException ex, HttpServletRequest request, Model model) {
        log.warn("资源不存在 [{}] {}：{}", request.getMethod(), request.getRequestURI(), ex.getMessage());
        model.addAttribute("errorMessage", ex.getMessage());
        return "error/not-found";
    }

    /** 参数缺失或类型不匹配：典型场景是表单未选择必填下拉项 */
    @ExceptionHandler({MissingServletRequestParameterException.class, MethodArgumentTypeMismatchException.class})
    public String handleBadParameter(Exception ex, HttpServletRequest request, Model model,
                                     RedirectAttributes redirectAttributes) {
        log.warn("参数异常 [{}] {}：{}", request.getMethod(), request.getRequestURI(), ex.getMessage());
        String field = null;
        if (ex instanceof MissingServletRequestParameterException missing) {
            field = missing.getParameterName();
        } else if (ex instanceof MethodArgumentTypeMismatchException mismatch) {
            field = mismatch.getName();
        }
        String message = "请求参数不完整或格式不正确"
                + (field == null ? "" : "（字段：" + field + "）")
                + "，请返回上一页重新填写后再提交。";
        return backWithMessage(message, request, model, redirectAttributes);
    }

    @ExceptionHandler(NoResourceFoundException.class)
    @ResponseStatus(HttpStatus.NOT_FOUND)
    public String handleNotFound(NoResourceFoundException ex, Model model) {
        log.debug("路径不存在：{}", ex.getResourcePath());
        model.addAttribute("errorMessage", "请求的地址不存在：" + ex.getResourcePath());
        return "error/not-found";
    }

    @ExceptionHandler(Exception.class)
    @ResponseStatus(HttpStatus.INTERNAL_SERVER_ERROR)
    public String handleUnknown(Exception ex, HttpServletRequest request, Model model) {
        log.error("系统异常 {} {}", request.getMethod(), request.getRequestURI(), ex);
        model.addAttribute("errorMessage", "系统处理请求时发生异常：" + ex.getClass().getSimpleName());
        model.addAttribute("status", 500);
        return "error/business";
    }

    /** 优先回到来源页并闪现提示；没有来源页时渲染错误页 */
    private String backWithMessage(String message, HttpServletRequest request, Model model,
                                   RedirectAttributes redirectAttributes) {
        String referer = request.getHeader("Referer");
        if (referer != null && !referer.isBlank()) {
            try {
                String path = java.net.URI.create(referer).getPath();
                if (referer.contains("/") && path != null && !path.isBlank()) {
                    redirectAttributes.addFlashAttribute("errorMessage", message);
                    return "redirect:" + path;
                }
            } catch (IllegalArgumentException ignored) {
                // 非法 Referer，退化为渲染错误页
            }
        }
        model.addAttribute("errorMessage", message);
        model.addAttribute("status", 400);
        return "error/business";
    }
}
