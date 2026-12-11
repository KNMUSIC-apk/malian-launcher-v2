/**
 * Microsoft / Xbox Live / Minecraft authentication.
 *
 * Flow (official Minecraft Services API):
 *  1. Device-code OAuth against login.live.com
 *  2. Xbox Live user authenticate  -> xbl token + user hash
 *  3. XSTS authorize               -> xsts token + user hash
 *  4. Minecraft login_with_xbox    -> Minecraft access token
 *  5. Minecraft profile lookup     -> username + uuid
 *
 * CLIENT_ID must be an Azure AD app registered with the
 * "XboxLive.signin offline_access" scope. The default below is the
 * public client id shipped with many open-source launchers; replace it
 * with your own registered app id for production builds.
 */
import type { Account, DeviceCodeResponse } from '../../shared/types'

export const MICROSOFT_CLIENT_ID = '00000000402b5328'
const OAUTH_SCOPE = 'XboxLive.signin offline_access'
const OAUTH_URL = 'https://login.live.com/oauth20/connect.srf'

let cancelled = false

export function cancelAuth(): void {
  cancelled = true
}

async function postForm(url: string, params: Record<string, string>): Promise<any> {
  const res = await fetch(url, {
    method: 'POST',
    headers: { 'Content-Type': 'application/x-www-form-urlencoded' },
    body: new URLSearchParams(params).toString()
  })
  const text = await res.text()
  try {
    return JSON.parse(text)
  } catch {
    throw new Error(`Unexpected response from ${url}: ${text.slice(0, 200)}`)
  }
}

async function postJson(url: string, body: unknown): Promise<any> {
  const res = await fetch(url, {
    method: 'POST',
    headers: { 'Content-Type': 'application/json' },
    body: JSON.stringify(body)
  })
  const text = await res.text()
  try {
    return JSON.parse(text)
  } catch {
    throw new Error(`Unexpected response from ${url}: ${text.slice(0, 200)}`)
  }
}

async function getJson(url: string, headers: Record<string, string>): Promise<any> {
  const res = await fetch(url, { headers })
  const text = await res.text()
  try {
    return JSON.parse(text)
  } catch {
    throw new Error(`Unexpected response from ${url}: ${text.slice(0, 200)}`)
  }
}

export async function requestDeviceCode(): Promise<DeviceCodeResponse> {
  cancelled = false
  const data = await postForm(OAUTH_URL, {
    client_id: MICROSOFT_CLIENT_ID,
    scope: OAUTH_SCOPE,
    device_code: 'true'
  })
  if (data.error) throw new Error(data.error_description || data.error)
  return {
    deviceCode: data.device_code,
    userCode: data.user_code,
    verificationUri: data.verification_uri,
    expiresIn: data.expires_in,
    interval: data.interval
  }
}

async function pollForToken(dc: DeviceCodeResponse): Promise<{ accessToken: string; refreshToken: string }> {
  const deadline = Date.now() + dc.expiresIn * 1000
  let interval = dc.interval
  while (Date.now() < deadline) {
    if (cancelled) throw new Error('cancelled')
    await new Promise((r) => setTimeout(r, interval * 1000))
    if (cancelled) throw new Error('cancelled')

    const data = await postForm(OAUTH_URL, {
      client_id: MICROSOFT_CLIENT_ID,
      scope: OAUTH_SCOPE,
      device_code: dc.deviceCode,
      grant_type: 'urn:ietf:params:oauth:grant-type:device_code'
    })

    if (data.access_token) {
      return { accessToken: data.access_token, refreshToken: data.refresh_token }
    }
    if (data.error === 'authorization_pending') continue
    if (data.error === 'authorization_declined') throw new Error('Bạn đã từ chối đăng nhập.')
    if (data.error === 'bad_verification_code') throw new Error('Mã xác thực không đúng.')
    if (data.error === 'expired_token') throw new Error('Mã thiết bị đã hết hạn, vui lòng thử lại.')
    if (data.error === 'slow_down') {
      interval += 5
      continue
    }
    if (data.error) throw new Error(data.error_description || data.error)
  }
  throw new Error('Hết thời gian chờ đăng nhập.')
}

async function xboxLiveAuthenticate(accessToken: string): Promise<{ token: string; userHash: string }> {
  const data = await postJson('https://user.auth.xboxlive.com/user/authenticate', {
    Properties: {
      AuthMethod: 'RPS',
      SiteName: 'user.auth.xboxlive.com',
      RpsTicket: `d=${accessToken}`
    },
    RelyingParty: 'http://auth.xboxlive.com',
    TokenType: 'JWT'
  })
  if (!data.Token) throw new Error('Xbox Live authentication failed.')
  return { token: data.Token, userHash: data.DisplayClaims?.xui?.[0]?.uhs?.[0] ?? '' }
}

async function xstsAuthorize(xblToken: string, userHash: string): Promise<string> {
  const data = await postJson('https://xsts.auth.xboxlive.com/xsts/authorize', {
    Properties: {
      UserTokens: [xblToken],
      SandboxId: 'RETAIL'
    },
    RelyingParty: 'rp://api.minecraftservices.com/',
    TokenType: 'JWT'
  })
  if (!data.Token) {
    const err = data.XErr
    if (err === 2148916233) throw new Error('Tài khoản này chưa có Xbox profile. Hãy tạo Xbox profile trước.')
    if (err === 2148916238) throw new Error('Tài khoản này chưa đủ tuổi (dưới 18).')
    throw new Error(`XSTS authorization failed (XErr ${err ?? 'unknown'}).`)
  }
  return data.Token
}

async function minecraftLogin(identityToken: string, userHash: string): Promise<string> {
  const data = await postJson('https://api.minecraftservices.com/authentication/login_with_xbox', {
    identityToken: `XBL3.0 x=${userHash};${identityToken}`
  })
  if (!data.access_token) throw new Error('Minecraft login failed.')
  return data.access_token
}

async function minecraftProfile(accessToken: string): Promise<{ username: string; uuid: string }> {
  const data = await getJson('https://api.minecraftservices.com/minecraft/profile', {
    Authorization: `Bearer ${accessToken}`
  })
  if (data.error) {
    if (data.error === 'NOT_FOUND') {
      throw new Error('Tài khoản chưa sở hữu Minecraft (Java & Bedrock).')
    }
    throw new Error(data.error_description || data.error)
  }
  return { username: data.name, uuid: data.id }
}

export async function loginWithMicrosoft(
  onDeviceCode: (dc: DeviceCodeResponse) => void,
  onWaiting: () => void
): Promise<Account> {
  const dc = await requestDeviceCode()
  onDeviceCode(dc)
  onWaiting()
  const { accessToken, refreshToken } = await pollForToken(dc)

  const xbl = await xboxLiveAuthenticate(accessToken)
  const xsts = await xstsAuthorize(xbl.token, xbl.userHash)
  const mcToken = await minecraftLogin(xsts, xbl.userHash)
  const profile = await minecraftProfile(mcToken)

  return {
    id: profile.uuid,
    username: profile.username,
    uuid: profile.uuid,
    accessToken: mcToken,
    refreshToken,
    accountType: 'microsoft',
    avatar: `https://mc-heads.net/avatar/${profile.uuid}/64`
  }
}

export async function refreshMicrosoftToken(refreshToken: string): Promise<Account | null> {
  try {
    const data = await postForm(OAUTH_URL, {
      client_id: MICROSOFT_CLIENT_ID,
      scope: OAUTH_SCOPE,
      refresh_token: refreshToken,
      grant_type: 'refresh_token'
    })
    if (!data.access_token) return null
    const xbl = await xboxLiveAuthenticate(data.access_token)
    const xsts = await xstsAuthorize(xbl.token, xbl.userHash)
    const mcToken = await minecraftLogin(xsts, xbl.userHash)
    const profile = await minecraftProfile(mcToken)
    return {
      id: profile.uuid,
      username: profile.username,
      uuid: profile.uuid,
      accessToken: mcToken,
      refreshToken: data.refresh_token ?? refreshToken,
      accountType: 'microsoft',
      avatar: `https://mc-heads.net/avatar/${profile.uuid}/64`
    }
  } catch {
    return null
  }
}
