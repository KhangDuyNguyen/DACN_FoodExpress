package vn.hutech.foodexpress.customer.cart.ui

import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.imePadding
import androidx.compose.material3.OutlinedTextField
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.draw.clip
import vn.hutech.foodexpress.customer.CatalogImage
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Add
import androidx.compose.material.icons.filled.Remove
import androidx.compose.material3.Checkbox
import androidx.compose.material3.CheckboxDefaults
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.ModalBottomSheet
import androidx.compose.material3.RadioButton
import androidx.compose.material3.RadioButtonDefaults
import androidx.compose.material3.Text
import androidx.compose.material3.rememberModalBottomSheetState
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import vn.hutech.foodexpress.customer.cart.defaultSelection
import vn.hutech.foodexpress.customer.cart.isSingleChoice
import vn.hutech.foodexpress.customer.cart.requiredCount
import vn.hutech.foodexpress.customer.cart.selectionErrors
import vn.hutech.foodexpress.customer.cart.toggleOption
import vn.hutech.foodexpress.customer.cart.unitPrice
import vn.hutech.foodexpress.customer.common.BrandOrange
import vn.hutech.foodexpress.customer.common.ErrorRed
import vn.hutech.foodexpress.customer.common.PrimaryButton
import vn.hutech.foodexpress.customer.common.formatVnd
import vn.hutech.foodexpress.customer.restaurants.data.model.MenuItemDto

/** Bottom sheet chon tuy chon (size, topping...) va so luong truoc khi them mon vao gio. */
@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun OptionPickerSheet(
    item: MenuItemDto,
    onDismiss: () -> Unit,
    onConfirm: (optionIds: List<Long>, quantity: Int, note: String?) -> Unit,
) {
    val sheetState = rememberModalBottomSheetState(skipPartiallyExpanded = true)
    var selection by remember(item.id) { mutableStateOf(defaultSelection(item)) }
    var quantity by remember(item.id) { mutableIntStateOf(1) }
    var note by remember(item.id) { mutableStateOf("") }
    var showErrors by remember(item.id) { mutableStateOf(false) }
    ModalBottomSheet(onDismissRequest = onDismiss, sheetState = sheetState, containerColor = Color.White) {
        OptionPickerContent(
            item = item,
            selection = selection,
            quantity = quantity,
            showErrors = showErrors,
            note = note,
            onNote = { note = it.take(255) },
            onToggle = { groupId, optionId ->
                val group = item.optionGroups.first { it.id == groupId }
                selection = selection + (groupId to toggleOption(group, selection[groupId].orEmpty(), optionId))
            },
            onQuantity = { quantity = it.coerceIn(1, 99) },
            onConfirm = {
                if (selectionErrors(item, selection).isEmpty()) {
                    onConfirm(selection.values.flatten(), quantity, note.trim().ifBlank { null })
                } else {
                    showErrors = true
                }
            },
        )
    }
}

@Composable
fun OptionPickerContent(
    item: MenuItemDto,
    selection: Map<Long, Set<Long>>,
    quantity: Int,
    showErrors: Boolean,
    onToggle: (groupId: Long, optionId: Long) -> Unit,
    onQuantity: (Int) -> Unit,
    onConfirm: () -> Unit,
    note: String = "",
    onNote: (String) -> Unit = {},
) {
    val errors = if (showErrors) selectionErrors(item, selection) else emptyMap()
    Column(Modifier.fillMaxWidth().imePadding().padding(horizontal = 18.dp).padding(bottom = 16.dp)) {
        Column(Modifier.weight(1f, fill = false).verticalScroll(rememberScrollState())) {
            CatalogImage(
                model = item.imageUrl,
                contentDescription = null,
                contentScale = ContentScale.Crop,
                modifier = Modifier.fillMaxWidth().height(148.dp).clip(RoundedCornerShape(16.dp)),
            )
            Spacer(Modifier.height(12.dp))
            Text(item.name, fontSize = 20.sp, fontWeight = FontWeight.Bold)
            if (!item.description.isNullOrBlank()) {
                Text(item.description, color = Color.DarkGray, fontSize = 14.sp, modifier = Modifier.padding(top = 4.dp))
            }
            Text(formatVnd(item.price), color = BrandOrange, fontWeight = FontWeight.SemiBold, modifier = Modifier.padding(top = 4.dp))
            item.optionGroups.forEach { group ->
                Spacer(Modifier.height(12.dp))
                HorizontalDivider(color = Color(0xFFEEEEEE))
                Row(Modifier.fillMaxWidth().padding(top = 10.dp), verticalAlignment = Alignment.CenterVertically) {
                    Text(group.name, fontWeight = FontWeight.SemiBold, modifier = Modifier.weight(1f))
                    val need = group.requiredCount()
                    val hint = when {
                        need > 0 && group.isSingleChoice() -> "Bắt buộc"
                        need > 0 -> "Chọn ${need}–${group.maxSelect}"
                        group.isSingleChoice() -> "Không bắt buộc"
                        else -> "Tối đa ${group.maxSelect}"
                    }
                    Text(
                        hint, fontSize = 11.sp, color = if (need > 0) BrandOrange else Color.Gray,
                        modifier = Modifier.background(Color(0xFFFFF3E0), RoundedCornerShape(6.dp)).padding(horizontal = 6.dp, vertical = 2.dp),
                    )
                }
                errors[group.id]?.let { Text(it, color = ErrorRed, fontSize = 12.sp) }
                group.options.forEach { option ->
                    val checked = option.id in selection[group.id].orEmpty()
                    Row(
                        Modifier
                            .fillMaxWidth()
                            .clickable(enabled = option.isAvailable) { onToggle(group.id, option.id) }
                            .padding(vertical = 2.dp),
                        verticalAlignment = Alignment.CenterVertically,
                    ) {
                        if (group.isSingleChoice()) {
                            RadioButton(
                                selected = checked, enabled = option.isAvailable, onClick = { onToggle(group.id, option.id) },
                                colors = RadioButtonDefaults.colors(selectedColor = BrandOrange),
                            )
                        } else {
                            Checkbox(
                                checked = checked, enabled = option.isAvailable, onCheckedChange = { onToggle(group.id, option.id) },
                                colors = CheckboxDefaults.colors(checkedColor = BrandOrange),
                            )
                        }
                        Text(
                            option.name + if (!option.isAvailable) " (hết)" else "",
                            color = if (option.isAvailable) Color.Unspecified else Color.Gray,
                            modifier = Modifier.weight(1f),
                        )
                        if (option.extraPrice > 0) Text("+${formatVnd(option.extraPrice)}", color = Color.Gray, fontSize = 13.sp)
                    }
                }
            }
            OutlinedTextField(
                value = note, onValueChange = onNote,
                label = { Text("Ghi chú cho món này") },
                modifier = Modifier.fillMaxWidth().padding(vertical = 12.dp),
                maxLines = 3,
            )
        }
        Spacer(Modifier.height(8.dp))
        Row(Modifier.fillMaxWidth(), verticalAlignment = Alignment.CenterVertically) {
            QuantityStepper(quantity, onMinus = { onQuantity(quantity - 1) }, onPlus = { onQuantity(quantity + 1) })
            Spacer(Modifier.width(16.dp))
            Text(
                formatVnd(unitPrice(item, selection) * quantity),
                fontSize = 18.sp, fontWeight = FontWeight.Bold,
                modifier = Modifier.weight(1f),
                textAlign = androidx.compose.ui.text.style.TextAlign.End,
            )
        }
        Spacer(Modifier.height(8.dp))
        PrimaryButton("Thêm vào giỏ", onClick = onConfirm)
    }
}

@Composable
fun QuantityStepper(quantity: Int, onMinus: () -> Unit, onPlus: () -> Unit, minusEnabled: Boolean = quantity > 1, plusEnabled: Boolean = quantity < 99) {
    Row(
        Modifier.background(Color(0xFFF2F2F2), RoundedCornerShape(20.dp)),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        IconButton(onClick = onMinus, enabled = minusEnabled, modifier = Modifier.size(36.dp)) {
            Icon(Icons.Filled.Remove, contentDescription = "Giảm", tint = if (minusEnabled) BrandOrange else Color.LightGray)
        }
        Text(quantity.toString(), fontWeight = FontWeight.SemiBold, modifier = Modifier.padding(horizontal = 4.dp))
        IconButton(onClick = onPlus, enabled = plusEnabled, modifier = Modifier.size(36.dp)) {
            Icon(Icons.Filled.Add, contentDescription = "Tăng", tint = if (plusEnabled) BrandOrange else Color.LightGray)
        }
    }
}
