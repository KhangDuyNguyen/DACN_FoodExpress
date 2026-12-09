package vn.hutech.fooddelivery.restaurant.dto;

/** 1 mon trong combo: id mon, ten hien tai cua mon, so phan. */
public record ComboItemDTO(long menuItemId, String name, int quantity) {}
