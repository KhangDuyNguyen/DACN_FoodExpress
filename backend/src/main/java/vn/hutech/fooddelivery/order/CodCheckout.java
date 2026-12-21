package vn.hutech.fooddelivery.order;

import vn.hutech.fooddelivery.cart.CartLine;
import vn.hutech.fooddelivery.cart.CartRow;
import vn.hutech.fooddelivery.order.dto.CreateOrderRequest;

import java.nio.ByteBuffer;
import java.nio.charset.StandardCharsets;
import java.security.MessageDigest;
import java.security.NoSuchAlgorithmException;
import java.util.HexFormat;
import java.util.List;

/** Stable across clients and restarts. Cart rows are ordered by line ID and options by menu order. */
final class CodCheckout {
    private CodCheckout() {}

    static String key(long userId, CartRow cart, List<CartLine> lines) {
        MessageDigest digest = sha256();
        append(digest, "cart-v1", userId, cart.id(), cart.restaurantId(), lines.size());
        for (var line : lines) {
            append(digest, line.cartItemId(), line.menuItemId(), line.comboId(), line.basePrice(),
                    line.quantity(), line.note(), line.options().size());
            for (var option : line.options()) {
                append(digest, option.id(), option.extraPrice());
            }
            append(digest, line.comboItems().size());
            for (String item : line.comboItems()) {
                append(digest, item);
            }
        }
        return HexFormat.of().formatHex(digest.digest());
    }

    static String requestHash(String key, CreateOrderRequest request) {
        MessageDigest digest = sha256();
        append(digest, "cod-v1", key, request.receiverName(), request.receiverPhone(), request.deliveryAddress(),
                request.deliveryLat(), request.deliveryLng(), request.note(), request.voucherCode(),
                request.paymentMethod());
        return HexFormat.of().formatHex(digest.digest());
    }

    // Length framing avoids ambiguous concatenations and distinguishes null from the empty string.
    private static void append(MessageDigest digest, Object... fields) {
        for (Object field : fields) {
            byte[] bytes = field == null ? null : field.toString().getBytes(StandardCharsets.UTF_8);
            digest.update(ByteBuffer.allocate(4).putInt(bytes == null ? -1 : bytes.length).array());
            if (bytes != null) digest.update(bytes);
        }
    }

    private static MessageDigest sha256() {
        try {
            return MessageDigest.getInstance("SHA-256");
        } catch (NoSuchAlgorithmException impossible) {
            throw new IllegalStateException(impossible);
        }
    }
}
