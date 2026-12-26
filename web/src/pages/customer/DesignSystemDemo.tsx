import { useState } from 'react';
import { MailOutlined, LockOutlined, UserOutlined } from '@ant-design/icons';
import { Button, Card, FormField, Modal, Skeleton, SkeletonText, SkeletonCircle, EmptyState } from '../../components/common';
import { theme } from '../../styles/theme';

export default function DesignSystemDemo() {
  const [showModal, setShowModal] = useState(false);
  const [formData, setFormData] = useState({ email: '', password: '', name: '' });

  return (
    <div className="min-h-screen bg-gray-50 p-4 md:p-8">
      <div className="max-w-6xl mx-auto">
        <h1 className="text-4xl font-bold text-gray-900 mb-2">FoodExpress Design System</h1>
        <p className="text-gray-600 mb-8">Component library và design tokens - Phase 1 Complete ✅</p>

        {/* Colors */}
        <section className="mb-12">
          <h2 className="text-2xl font-bold text-gray-900 mb-4">Colors</h2>
          
          <h3 className="text-lg font-semibold text-gray-700 mb-3">Primary (Green)</h3>
          <div className="grid grid-cols-5 md:grid-cols-10 gap-2 mb-6">
            {Object.entries(theme.colors.primary).map(([key, value]) => (
              <div key={key}>
                <div className="h-16 md:h-20 rounded-lg shadow-sm mb-2" style={{ backgroundColor: value }}></div>
                <p className="text-xs text-gray-600 font-mono">{key}</p>
              </div>
            ))}
          </div>

          <h3 className="text-lg font-semibold text-gray-700 mb-3">Gray (Neutrals)</h3>
          <div className="grid grid-cols-5 md:grid-cols-10 gap-2 mb-6">
            {Object.entries(theme.colors.gray).map(([key, value]) => (
              <div key={key}>
                <div className="h-16 md:h-20 rounded-lg shadow-sm mb-2 border border-gray-200" style={{ backgroundColor: value }}></div>
                <p className="text-xs text-gray-600 font-mono">{key}</p>
              </div>
            ))}
          </div>
        </section>

        {/* Buttons */}
        <section className="mb-12">
          <h2 className="text-2xl font-bold text-gray-900 mb-4">Buttons</h2>
          
          <Card className="p-6 mb-4">
            <h3 className="text-lg font-semibold text-gray-700 mb-3">Variants</h3>
            <div className="flex gap-3 flex-wrap">
              <Button variant="primary">Primary</Button>
              <Button variant="secondary">Secondary</Button>
              <Button variant="ghost">Ghost</Button>
              <Button variant="danger">Danger</Button>
              <Button variant="primary" disabled>Disabled</Button>
              <Button variant="primary" loading>Loading</Button>
            </div>
          </Card>

          <Card className="p-6">
            <h3 className="text-lg font-semibold text-gray-700 mb-3">Sizes</h3>
            <div className="flex gap-3 items-center flex-wrap">
              <Button size="small">Small (32px)</Button>
              <Button size="medium">Medium (40px)</Button>
              <Button size="large">Large (48px)</Button>
            </div>
          </Card>
        </section>

        {/* Form Fields */}
        <section className="mb-12">
          <h2 className="text-2xl font-bold text-gray-900 mb-4">Form Fields</h2>
          
          <Card className="p-6">
            <div className="max-w-md space-y-4">
              <FormField
                label="Email"
                name="email"
                type="email"
                placeholder="your@email.com"
                icon={<MailOutlined />}
                value={formData.email}
                onChange={(e) => setFormData({ ...formData, email: e.target.value })}
                helperText="Chúng tôi sẽ không chia sẻ email của bạn"
              />
              
              <FormField
                label="Mật khẩu"
                name="password"
                type="password"
                placeholder="••••••••"
                icon={<LockOutlined />}
                value={formData.password}
                onChange={(e) => setFormData({ ...formData, password: e.target.value })}
                required
                error={formData.password && formData.password.length < 8 ? 'Mật khẩu phải có ít nhất 8 ký tự' : undefined}
              />
              
              <FormField
                label="Họ tên"
                name="name"
                placeholder="Nguyễn Văn A"
                icon={<UserOutlined />}
                value={formData.name}
                onChange={(e) => setFormData({ ...formData, name: e.target.value })}
                required
              />
              
              <FormField
                label="Ghi chú"
                name="note"
                as="textarea"
                placeholder="Nhập ghi chú của bạn..."
                rows={3}
              />
            </div>
          </Card>
        </section>

        {/* Cards */}
        <section className="mb-12">
          <h2 className="text-2xl font-bold text-gray-900 mb-4">Cards</h2>
          
          <div className="grid md:grid-cols-3 gap-4">
            <Card className="p-6">
              <h3 className="text-lg font-bold text-gray-900 mb-2">Basic Card</h3>
              <p className="text-gray-600">Card với hover effect</p>
            </Card>
            
            <Card as="link" to="/restaurants" className="p-6">
              <h3 className="text-lg font-bold text-gray-900 mb-2">Link Card</h3>
              <p className="text-gray-600">Click để navigate →</p>
            </Card>
            
            <Card hover={false} className="p-6">
              <h3 className="text-lg font-bold text-gray-900 mb-2">No Hover</h3>
              <p className="text-gray-600">Card không có hover effect</p>
            </Card>
          </div>
        </section>

        {/* Modal */}
        <section className="mb-12">
          <h2 className="text-2xl font-bold text-gray-900 mb-4">Modal</h2>
          
          <Card className="p-6">
            <Button onClick={() => setShowModal(true)}>Open Modal</Button>
            
            <Modal
              open={showModal}
              onClose={() => setShowModal(false)}
              title="Example Modal"
              footer={
                <div className="flex gap-3 justify-end">
                  <Button variant="secondary" onClick={() => setShowModal(false)}>
                    Cancel
                  </Button>
                  <Button variant="primary" onClick={() => setShowModal(false)}>
                    Confirm
                  </Button>
                </div>
              }
            >
              <p className="text-gray-600">
                This is a modal dialog. Press ESC or click outside to close.
              </p>
              <p className="text-gray-600 mt-4">
                Modal có focus trap, keyboard accessible, và responsive.
              </p>
            </Modal>
          </Card>
        </section>

        {/* Skeleton Loaders */}
        <section className="mb-12">
          <h2 className="text-2xl font-bold text-gray-900 mb-4">Skeleton Loaders</h2>
          
          <div className="grid md:grid-cols-2 gap-4">
            <Card className="p-6">
              <h3 className="text-lg font-semibold text-gray-700 mb-4">Card Loading</h3>
              <div className="flex items-start gap-4">
                <SkeletonCircle size={60} />
                <div className="flex-1">
                  <Skeleton className="h-6 mb-2" width="60%" />
                  <SkeletonText lines={3} />
                </div>
              </div>
            </Card>
            
            <Card className="p-6">
              <h3 className="text-lg font-semibold text-gray-700 mb-4">List Loading</h3>
              <div className="space-y-4">
                {[1, 2, 3].map((i) => (
                  <div key={i} className="flex items-center gap-3">
                    <SkeletonCircle size={40} />
                    <div className="flex-1">
                      <Skeleton className="h-4 mb-2" />
                      <Skeleton className="h-3" width="70%" />
                    </div>
                  </div>
                ))}
              </div>
            </Card>
          </div>
        </section>

        {/* Empty States */}
        <section className="mb-12">
          <h2 className="text-2xl font-bold text-gray-900 mb-4">Empty States</h2>
          
          <div className="grid md:grid-cols-2 gap-4">
            <Card>
              <EmptyState
                icon="🛒"
                title="Giỏ hàng trống"
                description="Hãy thêm món ăn vào giỏ để đặt hàng"
                action={{
                  label: "Khám phá quán ngon",
                  onClick: () => alert('Navigate to restaurants')
                }}
              />
            </Card>
            
            <Card>
              <EmptyState
                icon="📦"
                title="Chưa có đơn hàng"
                description="Bạn chưa có đơn hàng nào"
              />
            </Card>
          </div>
        </section>

        {/* Shadows */}
        <section className="mb-12">
          <h2 className="text-2xl font-bold text-gray-900 mb-4">Shadows</h2>
          
          <div className="grid grid-cols-2 md:grid-cols-3 gap-6">
            {Object.entries(theme.shadows).map(([key, value]) => (
              <div key={key}>
                <div className="bg-white rounded-xl p-6 mb-2" style={{ boxShadow: value }}>
                  <p className="text-center font-semibold text-gray-700">{key}</p>
                </div>
              </div>
            ))}
          </div>
        </section>

        {/* Border Radius */}
        <section className="mb-12">
          <h2 className="text-2xl font-bold text-gray-900 mb-4">Border Radius</h2>
          
          <div className="flex gap-6 flex-wrap">
            {Object.entries(theme.borderRadius).map(([key, value]) => (
              <div key={key} className="text-center">
                <div className="w-24 h-24 bg-primary-500 mb-2" style={{ borderRadius: value }}></div>
                <p className="text-sm font-semibold text-gray-700">{key}</p>
                <p className="text-xs text-gray-500 font-mono">{value}</p>
              </div>
            ))}
          </div>
        </section>

        {/* Footer */}
        <footer className="mt-16 pt-8 border-t border-gray-200 text-center">
          <p className="text-sm text-gray-600 mb-2">
            FoodExpress Design System v1.0 • Phase 1 Complete ✅
          </p>
          <p className="text-xs text-gray-500">
            10/10 tasks complete • Ready for Phase 2
          </p>
        </footer>
      </div>
    </div>
  );
}
