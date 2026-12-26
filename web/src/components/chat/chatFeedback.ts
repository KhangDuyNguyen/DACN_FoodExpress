export function chatFeedback(status: number): string {
  if (status === 429) return 'Đã đạt giới hạn tư vấn. Bạn vẫn có thể chọn món trong thực đơn.'
  if (status === 422) return 'Bạn thử hỏi ngắn hơn hoặc chọn một nhóm món cụ thể nhé.'
  if (status === 504) return 'Trợ lý phản hồi chậm. Bạn có thể xem thực đơn hoặc thử lại sau.'
  if (status === 0) return 'Chưa nhận được phản hồi. Bạn kiểm tra kết nối rồi thử lại nhé.'
  if (status === 400) return 'Bạn kiểm tra lại câu hỏi hoặc bắt đầu cuộc trò chuyện mới nhé.'
  return 'Trợ lý đang tạm bận. Bạn vẫn có thể xem thực đơn và đặt món.'
}
