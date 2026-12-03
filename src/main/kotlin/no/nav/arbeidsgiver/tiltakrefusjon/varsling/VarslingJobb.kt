package no.nav.arbeidsgiver.tiltakrefusjon.varsling

import net.javacrumbs.shedlock.spring.annotation.SchedulerLock
import org.springframework.boot.autoconfigure.condition.ConditionalOnProperty
import org.springframework.scheduling.annotation.Scheduled
import org.springframework.stereotype.Component

@Component
@ConditionalOnProperty("tiltak-refusjon.kafka.enabled")
class VarslingJobb(
    val varslingService: VarslingService,
) {
    // Maks låsetid må være kortere enn to timer, slik at reservekjøringen kan ta over etter en krasj.
    @Scheduled(cron = "0 0 2,4 * * *")
    @SchedulerLock(
        name = "tiltak-refusjon-api-revarsling",
        lockAtMostFor = "PT110M",
        lockAtLeastFor = "PT1M"
    )
    fun sjekkForRevarsling() {
        varslingService.sendRevarsler()
    }

    // Cronjobb kjører kl 07:00 den 5 hver måned.
    @Scheduled(cron = "\${tiltak-refusjon.varsling.varsling-klar-cron}")
    @SchedulerLock(
        name = "tiltak-refusjon-api-varsling-klar",
        lockAtMostFor = "PT2H",
        lockAtLeastFor = "PT1M"
    )
    fun sjekkForVarslingKlar() {
        varslingService.sendKlarVarsler()
    }
}
