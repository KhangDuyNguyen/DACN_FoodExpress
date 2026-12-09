/**
 * Du doan thoi gian giao hang (tuan 8, Khang).
 *
 * <p>Don vao bep (OrderPlacedEvent): lay dac trung cua don (quang duong, thoi gian chuan bi cua quan, so mon,
 * so don quan dang lam, gio, thu), gui kem lich su cac don da giao sang AI service (POST /eta: hoi quy Ridge,
 * it du lieu thi dung cong thuc). Ket qua luu vao delivery_time_predictions va orders.estimated_minutes.
 * Don giao xong (OrderStatusChangedEvent DELIVERED): ghi so phut thuc te de do sai so.
 *
 * <p>AI service tat hoac loi thi tinh bang cong thuc du phong (EtaEstimate.fallback), khong anh huong dat don.
 * Moi moc thoi gian deu lay theo gio cua MySQL (NOW()) giong cac cot created_at/delivered_at cua don.
 */
package vn.hutech.fooddelivery.eta;
