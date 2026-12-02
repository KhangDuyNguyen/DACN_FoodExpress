import assert from 'node:assert/strict'
import { test } from 'node:test'
import { AxiosError, AxiosHeaders, type AxiosResponse } from 'axios'
import { getApiError } from './apiError.ts'

const GENERIC = { status: 0, message: 'Không kết nối được máy chủ, vui lòng thử lại', fieldErrors: {} }

function axiosErrorWith(status: number, data: unknown): AxiosError {
  const config = { headers: new AxiosHeaders() }
  const response = { status, statusText: '', headers: {}, config, data } as AxiosResponse
  return new AxiosError('Request failed', 'ERR_BAD_REQUEST', config, null, response)
}

test('reads message and field errors from the backend error body', () => {
  const err = axiosErrorWith(400, {
    status: 400,
    message: 'Dữ liệu không hợp lệ',
    fieldErrors: { phone: 'Số điện thoại không hợp lệ' },
  })
  assert.deepEqual(getApiError(err), {
    status: 400,
    message: 'Dữ liệu không hợp lệ',
    fieldErrors: { phone: 'Số điện thoại không hợp lệ' },
  })
})

test('defaults field errors to an empty object', () => {
  assert.deepEqual(getApiError(axiosErrorWith(409, { message: 'Hết lượt dùng voucher' })).fieldErrors, {})
})

test('falls back to a generic message when the server gave no ApiError body', () => {
  assert.deepEqual(getApiError(new AxiosError('Network Error', 'ERR_NETWORK')), GENERIC)
  assert.deepEqual(getApiError(axiosErrorWith(502, '<html>Bad Gateway</html>')), GENERIC)
  assert.deepEqual(getApiError(new Error('boom')), GENERIC)
})
