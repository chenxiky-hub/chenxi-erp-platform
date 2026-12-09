package cn.chenxiky.common.web.exception;

/** 业务异常：带错误码，全局异常处理器转成统一返回。 */
public class BizException extends RuntimeException {
    private final int code;

    public BizException(int code, String message) {
        super(message);
        this.code = code;
    }

    public int getCode() {
        return code;
    }
}
