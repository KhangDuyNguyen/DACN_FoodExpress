package vn.hutech.fooddelivery.restaurant;

import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;
import vn.hutech.fooddelivery.common.BadRequestException;
import vn.hutech.fooddelivery.common.ForbiddenException;
import vn.hutech.fooddelivery.common.NotFoundException;
import vn.hutech.fooddelivery.restaurant.dto.ComboDTO;
import vn.hutech.fooddelivery.restaurant.dto.ComboItemRequest;
import vn.hutech.fooddelivery.restaurant.dto.ComboRequest;

import java.util.HashSet;
import java.util.List;
import java.util.Set;

/**
 * Combo cua quan: chu quan tao/sua/xoa (gom nhieu mon voi gia rieng), khach xem trong menu va dat nhu mon thuong.
 * Combo chi gom mon cua chinh quan do.
 */
@Service
public class ComboService {

    private final ComboRepository combos;
    private final MerchantMenuRepository menuRepository;

    public ComboService(ComboRepository combos, MerchantMenuRepository menuRepository) {
        this.combos = combos;
        this.menuRepository = menuRepository;
    }

    /** Combo hien cho khach: chi combo chu quan dang bat ban (isAvailable = false khi co mon trong combo da het). */
    @Transactional(readOnly = true)
    public List<ComboDTO> publicCombos(long restaurantId) {
        return combos.findByRestaurant(restaurantId).stream().filter(ComboDTO::enabled).toList();
    }

    @Transactional(readOnly = true)
    public List<ComboDTO> merchantCombos(long restaurantId, long ownerUserId) {
        requireOwner(restaurantId, ownerUserId);
        return combos.findByRestaurant(restaurantId);
    }

    @Transactional
    public ComboDTO create(long restaurantId, long ownerUserId, ComboRequest req) {
        requireOwner(restaurantId, ownerUserId);
        validateItems(restaurantId, req.items());
        long comboId = combos.insert(restaurantId, req.name().trim(), clean(req.description()), req.price(),
                clean(req.imageUrl()), req.enabled());
        combos.replaceItems(comboId, req.items());
        return combos.findInRestaurant(restaurantId, comboId).orElseThrow();
    }

    @Transactional
    public ComboDTO update(long restaurantId, long comboId, long ownerUserId, ComboRequest req) {
        requireOwner(restaurantId, ownerUserId);
        validateItems(restaurantId, req.items());
        int updated = combos.update(restaurantId, comboId, req.name().trim(), clean(req.description()), req.price(),
                clean(req.imageUrl()), req.enabled());
        if (updated == 0) throw new NotFoundException("Không tìm thấy combo");
        combos.replaceItems(comboId, req.items());
        return combos.findInRestaurant(restaurantId, comboId).orElseThrow();
    }

    @Transactional
    public void delete(long restaurantId, long comboId, long ownerUserId) {
        requireOwner(restaurantId, ownerUserId);
        if (combos.delete(restaurantId, comboId) == 0) throw new NotFoundException("Không tìm thấy combo");
    }

    private void requireOwner(long restaurantId, long ownerUserId) {
        if (!menuRepository.isOwner(restaurantId, ownerUserId)) {
            throw new ForbiddenException("Bạn không có quyền thao tác với quán này");
        }
    }

    /** Moi mon chi chon 1 lan (so phan ghi o quantity) va phai thuoc quan nay. */
    private void validateItems(long restaurantId, List<ComboItemRequest> items) {
        Set<Long> ids = new HashSet<>();
        for (ComboItemRequest item : items) {
            if (!ids.add(item.menuItemId())) {
                throw new BadRequestException("Mỗi món chỉ chọn 1 lần trong combo, hãy tăng số phần thay vì thêm lại");
            }
        }
        if (combos.countItemsOfRestaurant(restaurantId, ids) != ids.size()) {
            throw new BadRequestException("Combo chỉ được gồm các món của quán này");
        }
    }

    private static String clean(String value) {
        return value == null || value.isBlank() ? null : value.trim();
    }
}
