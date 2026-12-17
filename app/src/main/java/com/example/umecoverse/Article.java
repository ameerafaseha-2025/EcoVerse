
package com.example.umecoverse;

public class Article {

    private String title;
    private String preview;
    private String sdgTag;
    private String content;

    public Article(String title, String preview,
                   String sdgTag, String content) {
        this.title = title;
        this.preview = preview;
        this.sdgTag = sdgTag;
        this.content = content;
    }

    public String getTitle() {
        return title;
    }

    public String getPreview() {
        return preview;
    }

    public String getSdgTag() {
        return sdgTag;
    }

    public String getContent() {
        return content;
    }
}
