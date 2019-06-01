package org.wso2.iot.agent.beans;

import java.io.Serializable;

public class SSLCertificate implements Serializable {
    private static final long serialVersionUID = 6720720391322217539L;
    private String certName;
    private String certContent;
    private String subjectDn;

    public String getCertName() {
        return certName;
    }

    public void setCertName(String certName) {
        this.certName = certName;
    }

    public String getCertContent() {
        return certContent;
    }

    public void setCertContent(String certContent) {
        this.certContent = certContent;
    }

    public String getSubjectDn() {
        return subjectDn;
    }

    public void setSubjectDn(String subjectDn) {
        this.subjectDn = subjectDn;
    }
}
