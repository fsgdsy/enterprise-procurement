package com.enterprise.procurement.request.application.service;

/** 当前用户不是该采购申请的申请人，无权执行操作。 */
public class RequestNotOwnedException extends ForbiddenException {
    public RequestNotOwnedException() {
        super("无权操作他人的采购申请");
    }
}
