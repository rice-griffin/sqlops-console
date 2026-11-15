package cn.ricegriffin.sqlops.common;

/**
 * 业务异常，由 GlobalExceptionHandler 转成 400 响应。
 */
public class BusinessException extends RuntimeException {

    public BusinessException(String message) {
        super(message);
    }

    public BusinessException(String message, Throwable cause) {
        super(message, cause);
    }
}
