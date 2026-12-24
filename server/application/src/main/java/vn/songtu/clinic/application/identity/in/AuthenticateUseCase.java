package vn.songtu.clinic.application.identity.in;

import vn.songtu.clinic.application.shared.Actor;

public interface AuthenticateUseCase {

    /** Đổi access token thành người thao tác. Ném 401 nếu token sai, hết hạn hoặc đã bị thu hồi. */
    Actor authenticate(String accessToken, String ip);
}
