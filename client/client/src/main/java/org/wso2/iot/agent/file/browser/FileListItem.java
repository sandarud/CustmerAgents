package org.wso2.iot.agent.file.browser;

/**
 * Created by inoshperera on 2/4/19.
 */

public class FileListItem {

    public String fileName;
    public String type;
    public String size;
    public String lastModified;

    public FileListItem(String name, String type, String size, String lastModified) {
        super();
        this.fileName = name;
        this.type = type;
        this.size = size;
        this.lastModified = lastModified;
    }
    public String getName() {
        return fileName;
    }
    public void setName(String name) {
        this.fileName = name;
    }
    public String getPrice() {
        return type;
    }
    public void setPrice(String type) {
        this.type = type;
    }
}
