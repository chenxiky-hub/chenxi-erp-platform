package cn.chenxiky.common.web.result;

import lombok.Data;

/**
 * 统一返回封装，参考 graceful-response 的思路，自己写一个最小实现避免外部依赖。
 */
@Data
public class R<T> {
    private int code;
    private String message;
    private T data;

    public static <T> R<T> ok(T data) {
        R<T> r = new R<>();
        r.code = 0;
        r.message = "ok";
        r.data = data;
        return r;
    }

    public static <T> R<T> fail(int code, String message) {
        R<T> r = new R<>();
        r.code = code;
        r.message = message;
        return r;
    }
}
