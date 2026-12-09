package vn.hutech.fooddelivery.restaurant;

import io.swagger.v3.oas.annotations.Operation;
import io.swagger.v3.oas.annotations.tags.Tag;
import jakarta.validation.Valid;
import org.springframework.http.HttpStatus;
import org.springframework.http.ResponseEntity;
import org.springframework.security.core.annotation.AuthenticationPrincipal;
import org.springframework.web.bind.annotation.DeleteMapping;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.PutMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RestController;
import vn.hutech.fooddelivery.restaurant.dto.ComboDTO;
import vn.hutech.fooddelivery.restaurant.dto.ComboRequest;
import vn.hutech.fooddelivery.security.AuthUser;

import java.util.List;

@RestController
@Tag(name = "Merchant - Combo", description = "Chủ quán quản lý combo (nhiều món, giá riêng)")
public class MerchantComboController {

    private final ComboService service;

    public MerchantComboController(ComboService service) {
        this.service = service;
    }

    @GetMapping("/api/merchant/restaurants/{id}/combos")
    @Operation(summary = "Danh sách combo của quán (kể cả combo đang tắt)")
    public List<ComboDTO> list(@PathVariable long id, @AuthenticationPrincipal AuthUser user) {
        return service.merchantCombos(id, user.id());
    }

    @PostMapping("/api/merchant/restaurants/{id}/combos")
    @Operation(summary = "Tạo combo")
    public ResponseEntity<ComboDTO> create(@PathVariable long id, @Valid @RequestBody ComboRequest req,
                                           @AuthenticationPrincipal AuthUser user) {
        return ResponseEntity.status(HttpStatus.CREATED).body(service.create(id, user.id(), req));
    }

    @PutMapping("/api/merchant/restaurants/{id}/combos/{comboId}")
    @Operation(summary = "Sửa combo (tên, giá, ảnh, bật/tắt, danh sách món)")
    public ComboDTO update(@PathVariable long id, @PathVariable long comboId, @Valid @RequestBody ComboRequest req,
                           @AuthenticationPrincipal AuthUser user) {
        return service.update(id, comboId, user.id(), req);
    }

    @DeleteMapping("/api/merchant/restaurants/{id}/combos/{comboId}")
    @Operation(summary = "Xóa combo (dòng combo trong giỏ của khách bị xóa theo, đơn cũ giữ tên combo)")
    public ResponseEntity<Void> delete(@PathVariable long id, @PathVariable long comboId,
                                       @AuthenticationPrincipal AuthUser user) {
        service.delete(id, comboId, user.id());
        return ResponseEntity.noContent().build();
    }
}
