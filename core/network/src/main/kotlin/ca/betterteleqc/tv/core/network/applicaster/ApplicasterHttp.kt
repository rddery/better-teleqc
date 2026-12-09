package ca.betterteleqc.tv.core.network.applicaster

import javax.inject.Qualifier

/** The shared [okhttp3.OkHttpClient] plus [ApplicasterHeaders]; use it only for requests to the Applicaster API. */
@Qualifier
@Retention(AnnotationRetention.RUNTIME)
annotation class ApplicasterHttp
