package com.companywe.communitydr.api.constant;

/** 공통코드 값 (comm_cd 테이블과 같다) */
public final class CommCd {
    private CommCd() {}

    public static final class LoginTyp { public static final String EMAIL = "EMAIL", KAKAO = "KAKAO"; }
    public static final class TermsTyp { public static final String SERVICE = "SERVICE", PRIVACY = "PRIVACY", KAKAO = "KAKAO"; }
    public static final class CrdtTyp { public static final String SAVING = "SAVING", STREAK = "STREAK", FIRST = "FIRST", SIGNUP = "SIGNUP"; }
    public static final class CrdtStat { public static final String SETTLING = "SETTLING", WAITING = "WAITING", PAID = "PAID"; }
    public static final class AcesAct { public static final String LOGIN = "LOGIN", LOGOUT = "LOGOUT", SIGNUP = "SIGNUP", WITHDRAW = "WITHDRAW"; }

    public static final class DvcTyp { public static final String METER = "METER", HEATPUMP = "HEATPUMP", EV = "EV"; }
    public static final class Season { public static final String OTHER = "OTHER", SUMMER = "SUMMER"; }

    public static final class EvtStat { public static final String PLANNED = "PLANNED", RUNNING = "RUNNING", ENDED = "ENDED", CANCELED = "CANCELED"; }
    public static final class AlarmTyp { public static final String PLANNED = "PLANNED", START = "START", END = "END", CANCEL = "CANCEL"; }
    public static final class Chnl { public static final String KAKAO = "KAKAO", SMS = "SMS"; }
    public static final class SendRslt { public static final String SUCCESS = "SUCCESS", FAIL = "FAIL", NOT_SENT = "NOT_SENT"; }

    /** 공통코드 유형 */
    public static final class Typ { public static final String AGE_GRP = "AGE_GRP"; }
}
