package vn.hutech.fooddelivery.common;

/** Ném ra khi dịch vụ AI / LLM bên ngoài tạm thời không phản hồi (HTTP 503). */
public class ServiceUnavailableException extends RuntimeException {
    public ServiceUnavailableException(String message) {
        super(message);
    }
}
