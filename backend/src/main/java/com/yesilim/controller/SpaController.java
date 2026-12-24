package com.yesilim.controller;

import org.springframework.stereotype.Controller;
import org.springframework.web.bind.annotation.GetMapping;

/**
 * React uygulamasının adresleri (ör. /bitkiler/5) tarayıcıda doğrudan açıldığında veya sayfa yenilendiğinde
 * isteği index.html'e yönlendirir; hangi sayfanın gösterileceğine React Router karar verir.
 * Liste bilinçli olarak açık yazılmıştır: API ve statik dosya istekleri bu yönlendirmeden etkilenmez.
 */
@Controller
public class SpaController {

    @GetMapping({"/", "/giris", "/kayit", "/bitkiler", "/bitkiler/**", "/takvim", "/istatistik",
            "/yonetim", "/yonetim/**", "/bahcivan", "/bahcivan/**", "/sorular", "/ayarlar"})
    public String index() {
        return "forward:/index.html";
    }
}
