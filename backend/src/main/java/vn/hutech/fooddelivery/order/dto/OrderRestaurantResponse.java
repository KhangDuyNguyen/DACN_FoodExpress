package vn.hutech.fooddelivery.order.dto;

/** Quan cua don hang, hien tren trang chi tiet don. */
public record OrderRestaurantResponse(
        long id,
        String name,
        String phone,
        String address,
        String logoUrl
) {
    public OrderRestaurantResponse(long id, String name, String phone, String address) {
        this(id, name, phone, address, null);
    }
}
