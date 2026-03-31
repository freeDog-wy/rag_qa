import request from '@/utils/request'

/**
 * 用户注册
 */
export function register(data: {
  username: string
  password: string
  confirmPassword: string
  nickname?: string
  email?: string
}) {
  return request.post('/user/register', data)
}

/**
 * 用户登录
 */
export function login(data: {
  username: string
  password: string
}) {
  return request.post('/user/login', data)
}
