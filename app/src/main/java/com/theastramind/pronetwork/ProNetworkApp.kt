package com.theastramind.pronetwork

import android.app.Application
import com.theastramind.pronetwork.data.AppRepository
import com.theastramind.pronetwork.data.DnsRepository
import com.theastramind.pronetwork.data.IndiaBandMonitor
import com.theastramind.pronetwork.data.MatchReadinessTester
import com.theastramind.pronetwork.data.NetworkMonitor
import com.theastramind.pronetwork.data.PreferencesRepository
import com.theastramind.pronetwork.service.ProNetworkController

class ProNetworkApp : Application() {

    lateinit var preferencesRepository: PreferencesRepository
        private set

    lateinit var appRepository: AppRepository
        private set

    lateinit var networkMonitor: NetworkMonitor
        private set

    lateinit var indiaBandMonitor: IndiaBandMonitor
        private set

    lateinit var dnsRepository: DnsRepository
        private set

    lateinit var matchReadinessTester: MatchReadinessTester
        private set

    lateinit var controller: ProNetworkController
        private set

    override fun onCreate() {
        super.onCreate()
        preferencesRepository = PreferencesRepository(this)
        appRepository = AppRepository(this)
        networkMonitor = NetworkMonitor(this)
        indiaBandMonitor = IndiaBandMonitor(this)
        dnsRepository = DnsRepository()
        matchReadinessTester = MatchReadinessTester()
        controller = ProNetworkController(this)
    }
}
