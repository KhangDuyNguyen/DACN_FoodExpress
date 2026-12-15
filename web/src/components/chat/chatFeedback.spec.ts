import test from 'node:test'
import assert from 'node:assert/strict'
import { chatFeedback } from './chatFeedback.ts'

test('chat keeps ordering available on outages without forwarding upstream messages', () => {
  for (const status of [500, 502, 503]) assert.match(chatFeedback(status), /đặt món/)
  assert.match(chatFeedback(0), /kết nối/)
  assert.match(chatFeedback(504), /chậm/)
})

test('chat distinguishes quota and context size failures', () => {
  assert.match(chatFeedback(429), /giới hạn/)
  assert.match(chatFeedback(422), /ngắn hơn/)
  assert.match(chatFeedback(400), /cuộc trò chuyện mới/)
})
