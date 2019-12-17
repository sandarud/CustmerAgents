/*
 *  Copyright (c) 2019, Entgra (pvt) Ltd. (http://entgra.io)
 *
 *  All Rights Reserved.
 *
 *  Unauthorized copying of this file, via any medium is strictly prohibited.
 *  Proprietary and confidential.
 */

/**
 * UserAdminUserAdminException.java
 * <p>
 * This file was auto-generated from WSDL
 * by the Apache Axis2 version: 1.7.9  Built on : Nov 16, 2018 (12:05:37 GMT)
 */
package io.entgra.emm.android.cliprovisioner;

public class UserAdminUserAdminException extends Exception {
    private static final long serialVersionUID = 1569960782453L;
    private io.entgra.emm.android.cliprovisioner.UserAdminStub.UserAdminUserAdminException faultMessage;

    public UserAdminUserAdminException() {
        super("UserAdminUserAdminException");
    }

    public UserAdminUserAdminException(String s) {
        super(s);
    }

    public UserAdminUserAdminException(String s,
                                       Throwable ex) {
        super(s, ex);
    }

    public UserAdminUserAdminException(Throwable cause) {
        super(cause);
    }

    public io.entgra.emm.android.cliprovisioner.UserAdminStub.UserAdminUserAdminException getFaultMessage() {
        return faultMessage;
    }

    public void setFaultMessage(
            io.entgra.emm.android.cliprovisioner.UserAdminStub.UserAdminUserAdminException msg) {
        faultMessage = msg;
    }
}
