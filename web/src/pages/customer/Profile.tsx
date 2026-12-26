import { useState } from 'react'
import { UserOutlined, MailOutlined, EnvironmentOutlined, LockOutlined, MobileOutlined, SaveOutlined,
  CustomerServiceOutlined, FileTextOutlined, EyeOutlined, EyeInvisibleOutlined } from '@ant-design/icons'
import { zodResolver } from '@hookform/resolvers/zod'
import { useMutation, useQueryClient } from '@tanstack/react-query'
import { useForm } from 'react-hook-form'
import { Link } from 'react-router-dom'
import { z } from 'zod'
import { getApiError } from '../../api/apiError'
import { changePassword, updateMe } from '../../api/auth'
import { useAuth } from '../../auth/useAuth'

// Quy tac giong backend (UpdateProfileRequest, ChangePasswordRequest) va giong trang dang ky
const profileSchema = z.object({
  fullName: z.string().trim().min(1, 'Vui lòng nhập họ tên').max(100, 'Họ tên tối đa 100 ký tự'),
  email: z.union([z.literal(''), z.email('Email không hợp lệ').max(150, 'Email tối đa 150 ký tự')]),
})

const passwordSchema = z
  .object({
    currentPassword: z.string().min(1, 'Vui lòng nhập mật khẩu hiện tại'),
    newPassword: z.string().min(8, 'Mật khẩu tối thiểu 8 ký tự').max(72, 'Mật khẩu tối đa 72 ký tự'),
    confirmPassword: z.string(),
  })
  .refine((v) => v.newPassword === v.confirmPassword, {
    message: 'Mật khẩu nhập lại không khớp',
    path: ['confirmPassword'],
  })

type ProfileValues = z.infer<typeof profileSchema>
type PasswordValues = z.infer<typeof passwordSchema>

const passwords = [
  ['currentPassword', 'Mật khẩu hiện tại'],
  ['newPassword', 'Mật khẩu mới'],
  ['confirmPassword', 'Nhập lại mật khẩu mới'],
] as const

export default function Profile() {
  const { user } = useAuth() // ProtectedRoute da bao dam co user
  const queryClient = useQueryClient()
  const [visible, setVisible] = useState<Partial<Record<keyof PasswordValues, boolean>>>({})

  const profileForm = useForm<ProfileValues>({
    resolver: zodResolver(profileSchema),
    defaultValues: { fullName: user?.fullName ?? '', email: user?.email ?? '' },
  })
  const passwordForm = useForm<PasswordValues>({
    resolver: zodResolver(passwordSchema),
    defaultValues: { currentPassword: '', newPassword: '', confirmPassword: '' },
  })

  const profileMutation = useMutation({
    mutationFn: updateMe,
    onSuccess: (updated) => {
      // Ghi de thong tin dang nhap dang luu: ten tren thanh dau trang doi theo ngay
      queryClient.setQueryData(['me'], updated)
      profileForm.reset({ fullName: updated.fullName, email: updated.email ?? '' })
    },
    onError: (error) => {
      // Loi tung o tu server (vd email sai dinh dang) hien ngay duoi o do
      for (const [field, message] of Object.entries(getApiError(error).fieldErrors)) {
        if (field === 'fullName' || field === 'email') profileForm.setError(field, { message })
      }
    },
  })

  const passwordMutation = useMutation({
    mutationFn: changePassword,
    onSuccess: () => { passwordForm.reset(); setVisible({}) },
    onError: (error) => {
      const { fieldErrors } = getApiError(error)
      if (fieldErrors.currentPassword) passwordForm.setError('currentPassword', { message: fieldErrors.currentPassword })
      if (fieldErrors.newPassword) passwordForm.setError('newPassword', { message: fieldErrors.newPassword })
    },
  })

  // Loi chung (khong gan voi o nao), vd "Email đã được đăng ký", "Mật khẩu hiện tại không đúng"
  function generalError(error: unknown) {
    const apiError = getApiError(error)
    return Object.keys(apiError.fieldErrors).length === 0 ? apiError.message : null
  }

  const profileErrors = profileForm.formState.errors
  const passwordErrors = passwordForm.formState.errors

  return (
    <div className="fe-profile">
      <nav aria-label="Tài khoản">
        <Link to="/profile" aria-current="page"><UserOutlined /> Thông tin tài khoản</Link>
        <Link to="/profile/addresses"><EnvironmentOutlined /> Sổ địa chỉ giao hàng</Link>
        <Link to="/orders"><FileTextOutlined /> Lịch sử đơn hàng</Link>
        <Link to="/support"><CustomerServiceOutlined /> Trung tâm hỗ trợ</Link>
      </nav>
      <section>
        <h1><UserOutlined /> Hồ sơ của tôi</h1>
        <div className="fe-card">
          <h2>Thông tin tài khoản</h2>
          <div className="fe-info">
            <form onSubmit={profileForm.handleSubmit(values => profileMutation.mutate(values))}>
              <div className="fe-field">
                <label htmlFor="profile-phone"><MobileOutlined /> Số điện thoại</label>
                <div><input id="profile-phone" value={user?.phone ?? ''} readOnly />
                  <small>Dùng để đăng nhập nên không đổi được.</small></div>
              </div>
              <div className="fe-field">
                <label htmlFor="profile-name"><UserOutlined /> Họ tên</label>
                <div><input id="profile-name" {...profileForm.register('fullName')} autoComplete="name" />
                  {profileErrors.fullName && <p role="alert">{profileErrors.fullName.message}</p>}</div>
              </div>
              <div className="fe-field">
                <label htmlFor="profile-email"><MailOutlined /> Email (không bắt buộc)</label>
                <div><input id="profile-email" {...profileForm.register('email')} autoComplete="email" />
                  {profileErrors.email && <p role="alert">{profileErrors.email.message}</p>}</div>
              </div>
              {profileMutation.isError && generalError(profileMutation.error) && <p role="alert">{generalError(profileMutation.error)}</p>}
              {profileMutation.isSuccess && !profileForm.formState.isDirty && <p role="status">Đã lưu thông tin.</p>}
              <button className="fe-primary" disabled={profileMutation.isPending}>
                <SaveOutlined /> {profileMutation.isPending ? 'Đang lưu…' : 'Lưu thông tin'}
              </button>
            </form>
            <aside>
              <span className="fe-avatar">{user?.fullName.trim().split(/\s+/).at(-1)?.charAt(0).toUpperCase()}</span>
              <strong>{user?.fullName}</strong><small>Khách hàng</small>
            </aside>
          </div>
        </div>
        <div className="fe-card">
          <h2>Đổi mật khẩu</h2>
          <form onSubmit={passwordForm.handleSubmit(({ currentPassword, newPassword }) =>
            passwordMutation.mutate({ currentPassword, newPassword }))}>
            {passwords.map(([key, label]) => (
              <div className="fe-field" key={key}>
                <label htmlFor={key}><LockOutlined /> {label}</label>
                <div>
                  <div className="fe-password">
                    <input id={key} type={visible[key] ? 'text' : 'password'} {...passwordForm.register(key)}
                      autoComplete={key === 'currentPassword' ? 'current-password' : 'new-password'} />
                    <button type="button" aria-pressed={!!visible[key]} aria-label={(visible[key] ? 'Ẩn ' : 'Hiện ') + label.toLowerCase()}
                      onClick={() => setVisible(prev => ({ ...prev, [key]: !prev[key] }))}>
                      {visible[key] ? <EyeInvisibleOutlined /> : <EyeOutlined />}
                    </button>
                  </div>
                  {passwordErrors[key] && <p role="alert">{passwordErrors[key].message}</p>}
                </div>
              </div>
            ))}
            {passwordMutation.isError && generalError(passwordMutation.error) && <p role="alert">{generalError(passwordMutation.error)}</p>}
            {passwordMutation.isSuccess && !passwordForm.formState.isDirty && <p role="status">Đã đổi mật khẩu.</p>}
            <button className="fe-primary" disabled={passwordMutation.isPending}>
              <LockOutlined /> {passwordMutation.isPending ? 'Đang đổi…' : 'Đổi mật khẩu'}
            </button>
          </form>
        </div>
      </section>
    </div>
  )
}
