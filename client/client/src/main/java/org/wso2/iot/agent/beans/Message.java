package org.wso2.iot.agent.beans;

public class Message {
    private String timestamp;
    private String body;
    private String sender;


    public Message(String timestamp, String body, String sender) {
        this.timestamp = timestamp;
        this.body = body;
        this.sender = sender;
    }

    public String getTimestamp() {
        return timestamp;
    }

    public void setTimestamp(String timestamp) {
        this.timestamp = timestamp;
    }

    public String getBody() {
        return body;
    }

    public void setBody(String body) {
        this.body = body;
    }

    public String getSender() {
        return sender;
    }

    public void setSender(String sender) {
        this.sender = sender;
    }
}
