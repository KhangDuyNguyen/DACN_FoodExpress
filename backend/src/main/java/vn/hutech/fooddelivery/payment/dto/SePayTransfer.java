package vn.hutech.fooddelivery.payment.dto;

import com.fasterxml.jackson.annotation.JsonIgnoreProperties;

import java.math.BigDecimal;

/**
 * 1 lan tien ra/vao tai khoan, SePay gui qua webhook. Chi doc cac truong can dung; dang chu y la KHONG doc
 * "accumulated" (so du tai khoan) de so du khong bi luu vao database.
 *
 * @param id            ma giao dich ben SePay, khong doi khi gui lai; ban gui thu tu trang quan tri SePay la 0
 * @param subAccount    tai khoan ao ma khach chuyen vao (null khi chuyen thang vao tai khoan chinh)
 * @param content       noi dung chuyen khoan, ngan hang co the chen them chu quanh noi dung khach go
 * @param transferType  "in" = tien vao, "out" = tien ra
 * @param referenceCode ma tham chieu cua ngan hang, admin dung de doi chieu sao ke
 */
@JsonIgnoreProperties(ignoreUnknown = true)
public record SePayTransfer(long id, String transactionDate, String accountNumber, String subAccount, String content,
                            String transferType, BigDecimal transferAmount, String referenceCode) {
}
