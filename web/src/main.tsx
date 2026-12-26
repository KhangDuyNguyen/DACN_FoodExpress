import { QueryClient, QueryClientProvider } from '@tanstack/react-query'
import { ConfigProvider } from 'antd'
import viVN from 'antd/locale/vi_VN'
import { StrictMode } from 'react'
import { createRoot } from 'react-dom/client'
import { BrowserRouter } from 'react-router-dom'
import App from './App.tsx'
import AuthProvider from './auth/AuthProvider'
import './index.css'

const queryClient = new QueryClient()

// Theme xanh lá toàn bộ ứng dụng (Ant Design ConfigProvider)
const greenTheme = {
  token: {
    colorPrimary: '#16a34a',
    colorPrimaryHover: '#15803d',
    colorPrimaryActive: '#14532d',
    colorSuccess: '#16a34a',
    colorLink: '#16a34a',
    colorLinkHover: '#15803d',
    borderRadius: 8,
  },
}

createRoot(document.getElementById('root')!).render(
  <StrictMode>
    <ConfigProvider theme={greenTheme} locale={viVN}>
      <QueryClientProvider client={queryClient}>
        <BrowserRouter>
          <AuthProvider>
            <App />
          </AuthProvider>
        </BrowserRouter>
      </QueryClientProvider>
    </ConfigProvider>
  </StrictMode>,
)
