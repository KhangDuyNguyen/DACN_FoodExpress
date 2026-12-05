package vn.hutech.fooddelivery.common;

/** Ném ra khi người dùng gửi vượt quá giới hạn tần suất (HTTP 429). */
public class TooManyRequestsException extends RuntimeException {
    public TooManyRequestsException(String message) {
        super(message);
    }
}
