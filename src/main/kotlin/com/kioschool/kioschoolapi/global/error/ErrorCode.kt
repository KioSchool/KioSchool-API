package com.kioschool.kioschoolapi.global.error

import org.springframework.http.HttpStatus

enum class ErrorCode(
    val status: HttpStatus,
    val defaultMessage: String,
) {
    // Common
    INVALID_INPUT(HttpStatus.BAD_REQUEST, "입력값이 올바르지 않습니다."),
    INTERNAL_ERROR(HttpStatus.INTERNAL_SERVER_ERROR, "서버 오류가 발생했습니다."),
    // 상품 사진·주점 대표사진 업로드 공통. 리사이저(scrimage)가 디코딩하지 못하는 파일은
    // 서버 잘못이 아니라 입력 잘못이므로 500이 아니라 415로 돌려준다.
    UNSUPPORTED_IMAGE_FORMAT(
        HttpStatus.UNSUPPORTED_MEDIA_TYPE,
        "이미지를 읽을 수 없는 형식입니다. 아이폰 사진(HEIC)이라면 JPEG나 PNG로 저장한 뒤 다시 올려주세요."
    ),

    // User
    USER_NOT_FOUND(HttpStatus.NOT_FOUND, "사용자를 찾을 수 없습니다."),
    LOGIN_FAILED(HttpStatus.UNAUTHORIZED, "로그인에 실패하였습니다."),
    NO_PERMISSION(HttpStatus.UNAUTHORIZED, "권한이 없습니다."),
    DUPLICATE_LOGIN_ID(HttpStatus.BAD_REQUEST, "회원가입 실패: 이미 사용 중인 아이디입니다."),
    DUPLICATE_EMAIL(HttpStatus.BAD_REQUEST, "회원가입 실패: 이미 가입된 이메일입니다."),
    EMAIL_NOT_VERIFIED(HttpStatus.BAD_REQUEST, "회원가입 실패: 이메일 인증이 필요합니다."),

    // Workspace
    WORKSPACE_INACCESSIBLE(HttpStatus.METHOD_NOT_ALLOWED, "접근 불가능한 워크스페이스입니다."),
    WORKSPACE_NOT_FOUND(HttpStatus.NOT_FOUND, "존재하지 않는 워크스페이스입니다."),
    WORKSPACE_TABLE_NOT_FOUND(HttpStatus.NOT_FOUND, "존재하지 않는 테이블입니다."),
    NO_PERMISSION_TO_CREATE_WORKSPACE(HttpStatus.UNAUTHORIZED, "워크스페이스를 생성할 권한이 없습니다. 계좌정보를 등록해주세요."),
    NO_PERMISSION_TO_INVITE(HttpStatus.FORBIDDEN, "초대 권한이 없습니다."),
    NO_PERMISSION_TO_JOIN_WORKSPACE(HttpStatus.FORBIDDEN, "워크스페이스를 가입 할 권한이 없습니다."),
    SUPER_ADMIN_WORKSPACE_READ_ONLY(HttpStatus.BAD_REQUEST, "최고 관리자(Super Admin)는 타인의 워크스페이스를 조회만 할 수 있으며, 수정(CUD)은 불가능합니다."),
    TABLE_POSITION_CONFLICT(HttpStatus.CONFLICT, "해당 위치에 이미 다른 테이블이 배치되어 있습니다."),
    INVALID_TABLE_POSITION(HttpStatus.BAD_REQUEST, "테이블 위치가 올바르지 않습니다."),
    INVALID_IMAGE_FOCAL_POINT(HttpStatus.BAD_REQUEST, "이미지 초점 위치가 올바르지 않습니다."),
    WORKSPACE_IMAGE_SLOT_MISMATCH(HttpStatus.BAD_REQUEST, "이미지 파일 수가 올바르지 않습니다."),
    WORKSPACE_IMAGE_NOT_FOUND(
        HttpStatus.BAD_REQUEST,
        "수정하려는 사진을 찾을 수 없습니다. 화면을 새로고침한 뒤 다시 시도해주세요."
    ),

    // Product
    NOT_FOUND_PRODUCT(HttpStatus.NOT_FOUND, "존재하지 않는 상품입니다."),
    NOT_SELLABLE_PRODUCT(HttpStatus.NOT_ACCEPTABLE, "판매할 수 없는 상품입니다."),
    CANNOT_DELETE_USING_PRODUCT_CATEGORY(HttpStatus.METHOD_NOT_ALLOWED, "해당 카테고리를 사용하는 상품이 존재합니다."),
    PRODUCT_USED_AS_SET_CONDITION(HttpStatus.CONFLICT, "세트 구성품의 연결 상품으로 쓰이는 상품은 삭제할 수 없습니다."),
    PRODUCT_TYPE_MISMATCH(HttpStatus.BAD_REQUEST, "상품 종류에 맞지 않는 요청입니다."),

    // Order
    EMPTY_ORDER_SESSION(HttpStatus.BAD_REQUEST, "예기치 않게 주문 내역이 없는 세션입니다. 세션 기록을 삭제하시겠습니까, 아니면 이대로 저장하시겠습니까?"),
    NO_ORDER_SESSION(HttpStatus.BAD_REQUEST, "테이블이 사용상태가 아니라 주문을 받을 수 없습니다. 주점 관리자에게 문의하세요."),
    ORDER_SESSION_ALREADY_EXIST(HttpStatus.BAD_REQUEST, "이미 테이블이 사용상태입니다."),
    TABLE_HASH_IS_NULL(HttpStatus.BAD_REQUEST, "주문 URL이 유효하지 않습니다. 주점 관리자에게 문의하세요."),
    INVALID_ORDER_QUANTITY(HttpStatus.BAD_REQUEST, "주문 수량이 올바르지 않습니다."),
    NOT_FOUND_ORDER_PRODUCT_COMPONENT(HttpStatus.NOT_FOUND, "존재하지 않는 세트 구성품입니다."),

    // Account / Toss
    BANK_NOT_FOUND(HttpStatus.NOT_FOUND, "은행을 찾을 수 없습니다."),
    BANK_TOSS_NAME_NOT_FOUND(HttpStatus.BAD_REQUEST, "해당 은행은 토스 명칭이 등록되어 있지 않습니다."),
    ACCOUNT_HOLDER_NOT_FOUND(HttpStatus.NOT_FOUND, "계좌 정보를 조회할 수 없습니다. 은행과 계좌번호를 다시 확인해주세요. 은행 점검 시간일 수도 있습니다."),
    ACCOUNT_HOLDER_LOOKUP_UNAVAILABLE(HttpStatus.UNPROCESSABLE_ENTITY, "지금은 예금주를 자동으로 확인할 수 없습니다. 페이지를 새로고침한 뒤 다시 등록해주세요."),
    DIFFERENT_ACCOUNT_NUMBER(HttpStatus.BAD_REQUEST, "토스 계좌와 사용자 계좌가 일치하지 않습니다."),
    INVALID_TOSS_ACCOUNT_URL(HttpStatus.BAD_REQUEST, "토스 송금 QR이 아닙니다. 토스 앱의 송금 QR 코드를 올려주세요."),
    ACCOUNT_NOT_REGISTERED(HttpStatus.BAD_REQUEST, "계좌를 먼저 등록해주세요."),

    // Donation
    DONATION_CLICK_NOT_FOUND(HttpStatus.NOT_FOUND, "존재하지 않는 후원 클릭입니다."),

    // Email
    DUPLICATE_EMAIL_DOMAIN(HttpStatus.BAD_REQUEST, "이미 등록된 도메인입니다."),
    NOT_VERIFIED_EMAIL_DOMAIN(HttpStatus.UNPROCESSABLE_ENTITY, "허용되지 않은 이메일 도메인입니다."),
    EMAIL_SEND_FAILURE(HttpStatus.INTERNAL_SERVER_ERROR, "이메일 전송에 실패했습니다."),
    EMAIL_CODE_EXPIRED(HttpStatus.BAD_REQUEST, "인증 코드가 만료되었습니다. 인증 코드를 다시 받아 주세요."),
    EMAIL_CODE_ATTEMPTS_EXCEEDED(HttpStatus.BAD_REQUEST, "인증 코드를 여러 번 틀렸습니다. 인증 코드를 다시 받아 주세요."),

    // Inquiry
    INQUIRY_NOT_FOUND(HttpStatus.NOT_FOUND, "존재하지 않는 문의입니다."),
    INQUIRY_ALREADY_ANSWERED(HttpStatus.CONFLICT, "이미 답변이 완료된 문의입니다."),
    INQUIRY_ALREADY_CLOSED(HttpStatus.CONFLICT, "이미 종결된 문의입니다."),
    INQUIRY_IMAGE_LIMIT_EXCEEDED(HttpStatus.BAD_REQUEST, "이미지는 최대 5장까지 첨부할 수 있습니다."),
    INQUIRY_IMAGE_TOO_LARGE(HttpStatus.PAYLOAD_TOO_LARGE, "이미지 한 장의 크기는 5MB를 넘을 수 없습니다."),
    INQUIRY_IMAGE_TYPE_NOT_ALLOWED(HttpStatus.UNSUPPORTED_MEDIA_TYPE, "JPEG, PNG, WebP 이미지만 첨부할 수 있습니다."),
    INQUIRY_RATE_LIMIT_EXCEEDED(HttpStatus.TOO_MANY_REQUESTS, "문의 접수 횟수 제한을 초과했습니다. 잠시 후 다시 시도해 주세요."),

    // Mail
    MAIL_THREAD_NOT_FOUND(HttpStatus.NOT_FOUND, "존재하지 않는 대화입니다."),
    MAIL_THREAD_STALE(HttpStatus.CONFLICT, "그사이 새 메일이 왔습니다. 새 메일을 확인한 뒤 다시 보내 주세요."),
    MAIL_RECIPIENT_UNAVAILABLE(HttpStatus.BAD_REQUEST, "메일을 받을 수 있는 주소가 없습니다."),
    MAIL_DAILY_LIMIT_EXCEEDED(HttpStatus.TOO_MANY_REQUESTS, "오늘 보낼 수 있는 메일을 모두 보냈습니다. 내일 다시 시도해 주세요."),
    MAIL_SEND_FAILURE(HttpStatus.BAD_GATEWAY, "메일 서비스와 연결하지 못했습니다. 잠시 후 다시 시도해 주세요."),
    MAIL_ATTACHMENT_UNAVAILABLE(HttpStatus.GONE, "내려받을 수 없는 파일입니다."),
    MAIL_CAMPAIGN_NOT_FOUND(HttpStatus.NOT_FOUND, "존재하지 않는 발송입니다."),
    MAIL_AUDIENCE_CHANGED(HttpStatus.CONFLICT, "받을 주점이 바뀌었습니다. 다시 확인한 뒤 보내 주세요."),
    MAIL_TEMPLATE_INVALID(HttpStatus.BAD_REQUEST, "메일 내용을 확인해 주세요. 쓸 수 없는 값이 있거나 링크가 올바르지 않습니다."),
    MAIL_UNSUBSCRIBE_TOKEN_INVALID(HttpStatus.NOT_FOUND, "링크가 올바르지 않습니다."),

    // Festival
    FESTIVAL_ALREADY_STARTED(HttpStatus.BAD_REQUEST, "이미 시작한 축제의 날짜는 바꿀 수 없습니다."),
    INVALID_OPERATING_DAYS(HttpStatus.BAD_REQUEST, "축제 날짜는 오늘부터 184일 안에서 고를 수 있고, 이어진 날은 7일까지입니다."),
    FESTIVAL_NOT_FOUND(HttpStatus.NOT_FOUND, "그날 시작한 축제가 없습니다."),
    FESTIVAL_NOT_STARTED(HttpStatus.BAD_REQUEST, "축제가 시작된 뒤부터 볼 수 있습니다."),
    FESTIVAL_NOT_ENDED(HttpStatus.BAD_REQUEST, "축제가 끝난 뒤에 만들 수 있습니다."),
    SETTLEMENT_CONFLICT(HttpStatus.CONFLICT, "다른 기기에서 먼저 저장했습니다. 다시 불러온 뒤 고쳐 주세요."),

    // Recap
    RECAP_NOT_FOUND(HttpStatus.NOT_FOUND, "RECAP을 찾을 수 없습니다."),
    RECAP_POSTER_NOT_FOUND(HttpStatus.NOT_FOUND, "포스터를 찾을 수 없습니다."),
    RECAP_POSTER_REDRAWING(HttpStatus.CONFLICT, "이미 다시 그리고 있습니다."),
    RECAP_REDRAW_LIMIT_EXCEEDED(HttpStatus.CONFLICT, "포스터는 두 번까지 다시 그릴 수 있습니다."),
    RECAP_NOT_RETRYABLE(HttpStatus.CONFLICT, "만드는 중이거나 다시 만들 것이 없습니다."),
    RECAP_DRAWING_LIMIT_EXCEEDED(HttpStatus.TOO_MANY_REQUESTS, "오늘 그릴 수 있는 포스터를 모두 그렸습니다."),

    // Festival Pass
    FESTIVAL_PASS_REQUIRED(HttpStatus.FORBIDDEN, "축제 패스가 필요합니다."),
    FESTIVAL_PASS_OWNER_ONLY(HttpStatus.FORBIDDEN, "주점을 만든 계정만 축제 패스를 살 수 있습니다."),
    FESTIVAL_PASS_NOT_ON_SALE(HttpStatus.BAD_REQUEST, "지금은 축제 패스를 살 수 없습니다."),
    FESTIVAL_PASS_ALREADY_ACTIVE(HttpStatus.CONFLICT, "이미 축제 패스를 쓰고 있습니다."),
    FESTIVAL_PASS_REQUEST_OPEN(HttpStatus.CONFLICT, "확인 중인 입금이 있습니다. 먼저 처리해 주세요."),
    FESTIVAL_PASS_REQUEST_NOT_FOUND(HttpStatus.NOT_FOUND, "입금 요청을 찾을 수 없습니다."),
    FESTIVAL_PASS_REQUEST_ALREADY_HANDLED(HttpStatus.CONFLICT, "이미 처리된 입금 요청입니다."),
    FESTIVAL_PASS_NOT_FOUND(HttpStatus.NOT_FOUND, "발급한 축제 패스를 찾을 수 없습니다."),
    FESTIVAL_PASS_SEASON_NOT_FOUND(HttpStatus.NOT_FOUND, "축제 패스 시즌을 찾을 수 없습니다."),
    FESTIVAL_PASS_SEASON_ALREADY_EXISTS(HttpStatus.CONFLICT, "같은 이름의 시즌이 있습니다."),
    FESTIVAL_PASS_SEASON_OVERLAPPED(HttpStatus.CONFLICT, "다른 시즌과 기간이 겹칩니다."),
    FESTIVAL_PASS_SEASON_IN_USE(HttpStatus.CONFLICT, "이미 산 주점이 있어 기간을 줄이거나 판매 시작일을 미룰 수 없습니다."),
    FESTIVAL_PASS_NOT_PAID(HttpStatus.BAD_REQUEST, "무료로 발급한 축제 패스는 환불할 수 없습니다. 발급 취소를 써 주세요."),
    ANALYTICS_UNAVAILABLE(HttpStatus.BAD_GATEWAY, "방문 기록을 불러오지 못했습니다. 잠시 후 다시 시도해 주세요."),

    // Menu Group
    MENU_GROUP_NOT_FOUND(HttpStatus.NOT_FOUND, "존재하지 않는 메뉴 묶음입니다."),
    MENU_GROUP_ALREADY_EXISTS(HttpStatus.CONFLICT, "이미 있는 메뉴 묶음입니다."),

    // Security
    AUTHENTICATION_REQUIRED(HttpStatus.UNAUTHORIZED, "로그인이 필요합니다."),
    ACCESS_DENIED(HttpStatus.FORBIDDEN, "접근 권한이 없습니다."),
    INVALID_JWT(HttpStatus.UNAUTHORIZED, "유효하지 않은 토큰입니다."),
    CAPTCHA_VERIFICATION_FAILED(HttpStatus.BAD_REQUEST, "자동 입력 방지 확인에 실패했습니다. 확인을 다시 완료한 뒤 시도해 주세요."),
}
