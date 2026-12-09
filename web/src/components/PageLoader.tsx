// Hien trong luc tai code cua trang (React.lazy). Chi dung Tailwind de file nay nhe, nam trong bundle chinh.
export default function PageLoader() {
  return (
    <div className="flex min-h-[40vh] items-center justify-center" role="status" aria-live="polite">
      <div className="h-8 w-8 animate-spin rounded-full border-4 border-orange-200 border-t-orange-500" />
      <span className="sr-only">Đang tải trang...</span>
    </div>
  )
}
