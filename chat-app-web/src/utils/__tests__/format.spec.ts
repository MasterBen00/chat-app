import { describe, it, expect } from 'vitest'
import { formatBytes } from '@/utils/format'

describe('formatBytes', () => {
  it('formats byte sizes into human units', () => {
    expect(formatBytes(512)).toBe('512 B')
    expect(formatBytes(2048)).toBe('2 KB')
    expect(formatBytes(5 * 1024 * 1024)).toBe('5.0 MB')
  })
})
