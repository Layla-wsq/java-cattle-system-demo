package com.chmsts.exception;

/**
 * 业务规则异常：状态机非法转换、容量超限、数据约束冲突等。
 * 由 {@link GlobalExceptionHandler} 统一呈现给用户，不暴露堆栈。
 */
public class BusinessException extends RuntimeException {

    public BusinessException(String message) {
        super(message);
    }

    public BusinessException(String message, Throwable cause) {
        super(message, cause);
    }
}
