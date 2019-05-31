package org.wso2.iot.agent.beans;

import android.os.Parcel;
import android.os.Parcelable;

public class SSLCertificate implements Parcelable {
    private String certName;
    private String certContent;
    private String subjectDn;

    public SSLCertificate() {

    }

    protected SSLCertificate(Parcel in) {
        certName = in.readStringNoHelper();
        certContent = in.readStringNoHelper();
        subjectDn = in.readStringNoHelper();
    }

    public static final Creator<SSLCertificate> CREATOR = new Creator<SSLCertificate>() {
        @Override
        public SSLCertificate createFromParcel(Parcel in) {
            return new SSLCertificate(in);
        }

        @Override
        public SSLCertificate[] newArray(int size) {
            return new SSLCertificate[size];
        }
    };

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

    @Override
    public int describeContents() {
        return 0;
    }

    @Override
    public void writeToParcel(Parcel dest, int flags) {
        dest.writeString(certName);
        dest.writeString(certContent);
        dest.writeString(subjectDn);
    }
}
