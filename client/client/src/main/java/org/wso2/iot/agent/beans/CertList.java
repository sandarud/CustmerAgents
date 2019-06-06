package org.wso2.iot.agent.beans;

import java.io.Serializable;
import java.util.ArrayList;
import java.util.List;

public class CertList implements Serializable {

    private List<SSLCertificate> certList = new ArrayList<>();
    private static final long serialVersionUID = -4970627918154820942L;

    public List<SSLCertificate> getCertList() {
        return certList;
    }

    public void setCertList(List<SSLCertificate> certList) {
        this.certList = certList;
    }
}
