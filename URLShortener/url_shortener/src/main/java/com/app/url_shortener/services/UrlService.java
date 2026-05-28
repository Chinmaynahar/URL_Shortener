package com.app.url_shortener.services;

import com.app.url_shortener.dtos.requests.ShortenRequest;
import com.app.url_shortener.dtos.responses.ShortenResponse;
import jakarta.servlet.http.HttpServletRequest;


public interface UrlService {

    ShortenResponse shorten(ShortenRequest request);

    String redirect(String shortCode, HttpServletRequest httpRequest);

    void delete(String shortCode, String apiDevKey);

    ShortenResponse getInfo(String shortCode);
}