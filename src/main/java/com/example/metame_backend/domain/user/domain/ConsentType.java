package com.example.metame_backend.domain.user.domain;

/**
 * 사용자 동의 종류.
 * <ul>
 *   <li>SERVICE, PRIVACY: 서비스 이용과 개인정보 처리의 필수 동의. 철회하려면 탈퇴해야 한다.</li>
 *   <li>SENSITIVE: 민감정보(감정 기록)를 AI로 분석하는 데 대한 동의. 철회하면 기록과 AI 기능이 막히고, 기록·AI 분석·AI 대화를 즉시 파기한다.</li>
 *   <li>MARKETING: 마케팅 정보 수신 동의(선택). 알림 설정의 marketing_consent와 같은 값을 쓴다.</li>
 *   <li>DELAYED_DELETION: 민감정보 철회를 1개월 보관 후 삭제로 골랐을 때 받는 보관 동의. 민감정보 동의 변경 API로만 바뀐다.</li>
 * </ul>
 */
public enum ConsentType {
    SERVICE(true),
    PRIVACY(true),
    SENSITIVE(false),
    MARKETING(false),
    DELAYED_DELETION(false);

    private final boolean requiredForAccount;

    ConsentType(boolean requiredForAccount) {
        this.requiredForAccount = requiredForAccount;
    }

    /** 계정을 유지하려면 반드시 동의해야 하는 항목인지 여부. */
    public boolean isRequiredForAccount() {
        return requiredForAccount;
    }
}
