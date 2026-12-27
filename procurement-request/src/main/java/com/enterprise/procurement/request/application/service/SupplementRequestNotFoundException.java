package com.enterprise.procurement.request.application.service;

/** 补充要求不存在。 */
public class SupplementRequestNotFoundException extends RuntimeException {
    public SupplementRequestNotFoundException() {
        super("补充要求不存在");
    }
}
