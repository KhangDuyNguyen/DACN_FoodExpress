import { Component, Suspense, useEffect, useState, type ReactNode } from 'react'

function Waiting() {
  const [slow, setSlow] = useState(false)
  useEffect(() => {
    const timer = window.setTimeout(() => setSlow(true), 8000)
    return () => window.clearTimeout(timer)
  }, [])
  return <section role="status" className="p-6">
    <h1 className="text-xl font-semibold">Giám sát tài xế</h1>
    <p>{slow ? 'Trang đang tải lâu hơn bình thường. Bạn có thể tiếp tục chờ hoặc tải lại.' : 'Đang tải trang giám sát…'}</p>
    {slow && <button className="text-orange-700 underline" onClick={() => window.location.reload()}>Tải lại trang</button>}
  </section>
}

export default class MonitorRoute extends Component<{ children: ReactNode }> {
  state = { failed: false }
  static getDerivedStateFromError() { return { failed: true } }
  render() {
    if (this.state.failed) return <div role="alert" className="p-6">
      Không thể mở trang giám sát. <button className="text-orange-700 underline" onClick={() => window.location.reload()}>Tải lại trang</button>
    </div>
    return <Suspense fallback={<Waiting />}>{this.props.children}</Suspense>
  }
}
