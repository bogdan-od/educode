package com.educode.educodeApi.interfaces;

import java.io.IOException;

public interface StaticJsonProvider {
    boolean supports(String name);

    CachedJson get(String name) throws IOException;

    class CachedJson {
        private final String json;
        private final String etag;

        public CachedJson(String json, String etag) {
            this.json = json;
            this.etag = etag;
        }
        public String getJson() { return json; }
        public String getEtag() { return etag; }
    }
}

