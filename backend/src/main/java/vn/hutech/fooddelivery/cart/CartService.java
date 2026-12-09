package vn.hutech.fooddelivery.cart;

import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;
import vn.hutech.fooddelivery.cart.CartRepository.CartRestaurant;
import vn.hutech.fooddelivery.cart.dto.AddCartItemRequest;
import vn.hutech.fooddelivery.cart.dto.CartItemResponse;
import vn.hutech.fooddelivery.cart.dto.CartResponse;
import vn.hutech.fooddelivery.cart.dto.UpdateCartItemRequest;
import vn.hutech.fooddelivery.common.BadRequestException;
import vn.hutech.fooddelivery.common.ConflictException;
import vn.hutech.fooddelivery.common.NotFoundException;
import vn.hutech.fooddelivery.order.OrderPricing;

import java.util.HashSet;
import java.util.List;
import java.util.Objects;
import java.util.Optional;
import java.util.Set;

/**
 * Nghiep vu gio hang. Moi khach co toi da 1 gio, va 1 gio chi chua mon cua 1 quan.
 * userId luon lay tu token (controller), nen khach chi doc/sua duoc gio cua chinh minh.
 */
@Service
public class CartService {

    static final int MAX_QUANTITY = 99;

    private final CartRepository cartRepository;

    public CartService(CartRepository cartRepository) {
        this.cartRepository = cartRepository;
    }

    @Transactional(readOnly = true)
    public CartResponse getCart(long userId) {
        return cartRepository.findByUserId(userId)
                .map(this::toResponse)
                .orElse(CartResponse.empty());
    }

    @Transactional
    public CartResponse addItem(long userId, AddCartItemRequest req) {
        if (req.isCombo()) {
            return addCombo(userId, req);
        }
        MenuItemInfo item = cartRepository.findMenuItemInfo(req.menuItemId())
                .orElseThrow(() -> new NotFoundException("Không tìm thấy món"));
        if (!item.restaurantCanOrder()) {
            throw new ConflictException("Quán đang đóng cửa, chưa đặt món được");
        }
        if (!item.available() || !item.categoryActive()) {
            throw new ConflictException("Món \"" + item.name() + "\" đã hết");
        }
        // Tuy chon (size, topping...): dung cua mon nay, con ban, du so luong moi nhom (luat o OptionRules)
        Optional<String> optionProblem = OptionRules.findProblem(
                cartRepository.findItemOptions(item.id()), req.optionIds());
        if (optionProblem.isPresent()) {
            throw new BadRequestException(optionProblem.get());
        }
        String note = cleanNote(req.note());
        long cartId = lockCartOfRestaurant(userId, item.restaurantId(), req.replaceCart());

        // Cung mon, cung ghi chu VA cung bo tuy chon thi cong don so luong; khac thi them dong moi
        Optional<CartLine> same = findSameLine(cartId, item.id(), note, req.optionIds());
        if (same.isPresent()) {
            addQuantity(same.get(), req.quantity());
        } else {
            long cartItemId = cartRepository.insertItem(cartId, item.id(), req.quantity(), note);
            cartRepository.insertItemOptions(cartItemId, req.optionIds());
        }
        return getCart(userId);
    }

    /** Them combo (tuan 8): combo khong co tuy chon; cung combo cung ghi chu thi cong don so luong. */
    private CartResponse addCombo(long userId, AddCartItemRequest req) {
        if (!req.optionIds().isEmpty()) {
            throw new BadRequestException("Combo không có tùy chọn");
        }
        ComboInfo combo = cartRepository.findComboInfo(req.comboId())
                .orElseThrow(() -> new NotFoundException("Không tìm thấy combo"));
        if (!combo.restaurantCanOrder()) {
            throw new ConflictException("Quán đang đóng cửa, chưa đặt món được");
        }
        if (!combo.available()) {
            throw new ConflictException("Combo \"" + combo.name() + "\" đã hết");
        }
        String note = cleanNote(req.note());
        long cartId = lockCartOfRestaurant(userId, combo.restaurantId(), req.replaceCart());

        Optional<CartLine> same = cartRepository.findLines(cartId).stream()
                .filter(line -> Objects.equals(line.comboId(), combo.id()) && Objects.equals(line.note(), note))
                .findFirst();
        if (same.isPresent()) {
            addQuantity(same.get(), req.quantity());
        } else {
            cartRepository.insertComboItem(cartId, combo.id(), req.quantity(), note);
        }
        return getCart(userId);
    }

    /**
     * Khoa gio cua khach den het transaction va tra ve id gio cua quan restaurantId.
     * Chua co gio thi tao moi; gio dang chua mon quan khac thi chi doi quan khi khach dong y (replaceCart).
     * Gio da rong (vd quan xoa mon/combo, dong trong gio bi xoa theo) thi doi quan luon, khong can hoi.
     */
    private long lockCartOfRestaurant(long userId, long restaurantId, boolean replaceCart) {
        Optional<CartRow> existing = cartRepository.findByUserIdForUpdate(userId);
        if (existing.isEmpty()) {
            return cartRepository.insertCart(userId, restaurantId);
        }
        long cartId = existing.get().id();
        if (existing.get().restaurantId() != restaurantId) {
            if (!replaceCart && cartRepository.countItems(cartId) > 0) {
                throw new ConflictException("Giỏ hàng đang có món của quán khác");
            }
            // Khach dong y bo gio cu: xoa het mon cu, chuyen gio sang quan moi
            cartRepository.deleteAllItems(cartId);
            cartRepository.updateRestaurant(cartId, restaurantId);
        }
        return cartId;
    }

    private void addQuantity(CartLine line, int quantity) {
        int newQuantity = line.quantity() + quantity;
        if (newQuantity > MAX_QUANTITY) {
            throw new ConflictException("Mỗi món tối đa " + MAX_QUANTITY + " phần");
        }
        cartRepository.updateQuantity(line.cartItemId(), newQuantity);
    }

    /**
     * Tim dong mon le da co trong gio cung mon, cung ghi chu, cung bo tuy chon. So sanh bo tuy chon bang Set
     * nen khong phu thuoc thu tu client gui (vd [Lon, Thach] va [Thach, Lon] la mot).
     */
    private Optional<CartLine> findSameLine(long cartId, long menuItemId, String note, List<Long> optionIds) {
        Set<Long> chosen = new HashSet<>(optionIds);
        return cartRepository.findLines(cartId).stream()
                .filter(line -> !line.isCombo()
                        && line.menuItemId() == menuItemId
                        && Objects.equals(line.note(), note)
                        && new HashSet<>(line.optionIds()).equals(chosen))
                .findFirst();
    }

    @Transactional
    public CartResponse updateItem(long userId, long cartItemId, UpdateCartItemRequest req) {
        int updated = cartRepository.updateItemOfUser(userId, cartItemId, req.quantity(), cleanNote(req.note()));
        if (updated == 0) {
            // Khong co dong nay, hoac dong nay nam trong gio cua nguoi khac
            throw new NotFoundException("Không tìm thấy món trong giỏ hàng");
        }
        return getCart(userId);
    }

    @Transactional
    public CartResponse removeItem(long userId, long cartItemId) {
        int deleted = cartRepository.deleteItemOfUser(userId, cartItemId);
        if (deleted == 0) {
            throw new NotFoundException("Không tìm thấy món trong giỏ hàng");
        }
        // Xoa mon cuoi cung thi xoa luon gio, lan sau them mon cua quan nao cung duoc
        cartRepository.findByUserId(userId).ifPresent(cart -> {
            if (cartRepository.countItems(cart.id()) == 0) {
                cartRepository.deleteCart(cart.id());
            }
        });
        return getCart(userId);
    }

    @Transactional
    public void clearCart(long userId) {
        cartRepository.deleteByUserId(userId);
    }

    private CartResponse toResponse(CartRow cart) {
        List<CartLine> lines = cartRepository.findLines(cart.id());
        CartRestaurant restaurant = cartRepository.findRestaurant(cart.restaurantId())
                .orElseThrow(() -> new NotFoundException("Không tìm thấy quán của giỏ hàng"));
        int itemCount = lines.stream().mapToInt(CartLine::quantity).sum();
        return new CartResponse(
                restaurant.id(),
                restaurant.name(),
                restaurant.minOrderAmount(),
                lines.stream().map(CartItemResponse::from).toList(),
                itemCount,
                OrderPricing.subtotal(lines)
        );
    }

    /** Ghi chu toan dau cach -> null, de "" va null duoc coi la cung mot ghi chu khi cong don. */
    private static String cleanNote(String note) {
        return note == null || note.isBlank() ? null : note.trim();
    }
}
