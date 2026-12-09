package com.companywe.communitydr.api.constant;

/** 코드 값 (dr_code 테이블과 같다) */
public final class CommCd {
    private CommCd() {}

    public static final class LoginTyp { public static final String EMAIL = "EMAIL", KAKAO = "KAKAO"; }
    public static final class UserStat { public static final String PENDING = "PENDING", APPROVED = "APPROVED", REJECTED = "REJECTED", WITHDRAWN = "WITHDRAWN"; }
    /** 사전 등록(명단과 맞아 바로 승인) / 관리사무소 승인 */
    public static final class JoinRoute { public static final String PRE_REGISTERED = "PRE_REGISTERED", OFFICE_APPROVED = "OFFICE_APPROVED"; }
    /** 세대주 / 세대원 */
    public static final class HouseholdRole { public static final String HEAD = "HEAD", MEMBER = "MEMBER"; }
    /** 동의서 접수방법: 오프라인(종이, 현장) / 온라인(구글 폼) */
    public static final class ReceiptMethod { public static final String OFFLINE = "OFFLINE", ONLINE = "ONLINE"; }
    public static final class TermsTyp { public static final String SERVICE = "SERVICE", PRIVACY = "PRIVACY", MARKETING = "MARKETING", KAKAO = "KAKAO"; }
    /** 회원가입 / 첫 참여 / 연속 참여 / 감축 성과금 / 목표 달성금 / 연속 목표 달성금 */
    public static final class CrdtTyp { public static final String SIGNUP = "SIGNUP", FIRST = "FIRST", STREAK = "STREAK", REDUCTION = "REDUCTION", GOAL = "GOAL", GOAL_STREAK = "GOAL_STREAK"; }
    public static final class CrdtStat { public static final String SETTLING = "SETTLING", WAITING = "WAITING", PAID = "PAID"; }
    public static final class AcesAct { public static final String LOGIN = "LOGIN", LOGOUT = "LOGOUT", SIGNUP = "SIGNUP", WITHDRAW = "WITHDRAW"; }
    public static final class Season { public static final String OTHER = "OTHER", SUMMER = "SUMMER"; }
    public static final class EvtStat { public static final String PLANNED = "PLANNED", RUNNING = "RUNNING", ENDED = "ENDED", CANCELED = "CANCELED"; }
    /** 정산 전 / 정산 완료 / 계측값이 없어 건너뜀 */
    public static final class SettleStat { public static final String WAITING = "WAITING", DONE = "DONE", SKIPPED = "SKIPPED"; }
    /** 알림톡 템플릿 6종: 예정 / 시작 / 참여 완료 / 감축 독려 / 종료 / 취소 */
    public static final class AlarmTyp { public static final String PLANNED = "PLANNED", START = "START", JOIN = "JOIN", URGE = "URGE", END = "END", CANCEL = "CANCEL"; }
    public static final class Chnl { public static final String KAKAO = "KAKAO", SMS = "SMS"; }
    public static final class SendRslt { public static final String SUCCESS = "SUCCESS", FAIL = "FAIL", NOT_SENT = "NOT_SENT"; }
    public static final class PeakPeriod { public static final String DAY = "DAY", MONTH = "MONTH"; }

    /** 코드 묶음 (dr_code.type) */
    public static final class Typ {
        public static final String ROLE = "ROLE", LOGIN_TYPE = "LOGIN_TYPE", USER_STATUS = "USER_STATUS", JOIN_ROUTE = "JOIN_ROUTE",
                EVENT_STATUS = "EVENT_STATUS", SETTLE_STATUS = "SETTLE_STATUS",
                CREDIT_TYPE = "CREDIT_TYPE", CREDIT_STATUS = "CREDIT_STATUS", ALARM_TYPE = "ALARM_TYPE", CHANNEL = "CHANNEL",
                SEND_RESULT = "SEND_RESULT", TERMS_TYPE = "TERMS_TYPE", SEASON = "SEASON",
                HOUSEHOLD_ROLE = "HOUSEHOLD_ROLE", RECEIPT_METHOD = "RECEIPT_METHOD";
    }
}
