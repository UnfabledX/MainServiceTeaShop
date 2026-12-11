package com.leka.teashop.common;

import jakarta.servlet.http.HttpServletRequest;
import org.springframework.web.util.UriComponentsBuilder;

import java.util.ArrayList;
import java.util.List;

/**
 * Page links for a list page: first, last, the current page and its neighbours, with gaps between.
 * Links keep the request's other query parameters (sort, filters) and only change {@code page}.
 */
public record Pager(int current, int total, String previousUrl, String nextUrl, List<Link> links) {

    /** A page link, or a gap ("…") when {@code number} is null. */
    public record Link(Integer number, String url, boolean current) {
        public boolean gap() {
            return number == null;
        }
    }

    public static Pager of(int current, int total, HttpServletRequest request) {
        int page = Math.max(1, Math.min(current, Math.max(total, 1)));
        List<Link> links = new ArrayList<>();
        int last = 0;
        for (int n = 1; n <= total; n++) {
            boolean shown = n == 1 || n == total || Math.abs(n - page) <= 1;
            if (!shown) {
                continue;
            }
            if (n - last > 1) {
                links.add(new Link(null, null, false));
            }
            links.add(new Link(n, url(request, n), n == page));
            last = n;
        }
        return new Pager(page, total,
                page > 1 ? url(request, page - 1) : null,
                page < total ? url(request, page + 1) : null,
                links);
    }

    public boolean visible() {
        return total > 1;
    }

    private static String url(HttpServletRequest request, int page) {
        return UriComponentsBuilder.fromPath(request.getRequestURI())
                .query(request.getQueryString())
                .replaceQueryParam("lang")
                .replaceQueryParam("page", page)
                .build()
                .toUriString();
    }
}
