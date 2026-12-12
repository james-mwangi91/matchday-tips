package com.matchdaytips.app.ui

import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.runtime.Composable
import androidx.compose.ui.Modifier
import androidx.compose.ui.viewinterop.AndroidView
import com.google.android.gms.ads.AdRequest
import com.google.android.gms.ads.AdSize
import com.google.android.gms.ads.AdView
import com.google.android.gms.ads.MobileAds

private var adsStarted = false

/**
 * AdMob banner, shown only when config.json has ads.enabled = true.
 * Use Google's test unit id (ca-app-pub-3940256099942544/6300978111)
 * until AdMob approves your app, then put your real unit id in config.json.
 */
@Composable
fun AdBanner(unitId: String) {
    AndroidView(
        modifier = Modifier.fillMaxWidth(),
        factory = { context ->
            if (!adsStarted) {
                MobileAds.initialize(context)
                adsStarted = true
            }
            AdView(context).apply {
                setAdSize(AdSize.BANNER)
                adUnitId = unitId
                loadAd(AdRequest.Builder().build())
            }
        },
    )
}
