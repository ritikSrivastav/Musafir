package com.ritik.musafir.data

import com.ritik.musafir.planner.LatLng
import com.ritik.musafir.planner.ItineraryPlanner
import kotlin.time.Clock
import kotlin.time.ExperimentalTime

/*
 * Hand-checked travel rules for Himachal Pradesh and Uttarakhand. They ship inside the app so they
 * work offline. Fees, quotas and dates change, so every item names its official source and the
 * year it was checked; the app always says "check before you go".
 *
 * Checked December 2026 against: rohtangpermits.hp.gov.in, registrationandtouristcare.uk.gov.in,
 * hplahaulspiti.nic.in (foreigner section), Uttarakhand Forest Department (Gangotri National Park,
 * Valley of Flowers), BRO/Tribune reports for pass seasons.
 */

/** Who a permit applies to. */
enum class Who(val label: String) { EVERYONE("Everyone"), FOREIGNERS("Foreign nationals only"), INDIANS("Indian citizens") }

data class PermitRule(
    val id: String,
    val title: String,
    val who: Who,
    val summary: String,
    val howTo: String,
    val officialUrl: String?,
    /** Areas the rule covers: a centre and radius in km each. */
    val areas: List<Pair<LatLng, Double>>,
)

/** A pass or road that shuts every winter. Months are 1–12, inclusive, the usual open window. */
data class SeasonalRoad(
    val name: String,
    val at: LatLng,
    val radiusKm: Double,
    val openFrom: Int,
    val openTo: Int,
    val note: String,
)

data class Trek(
    val name: String,
    val state: String,
    val at: LatLng,
    val difficulty: String,
    val days: String,
    val maxAltitudeM: Int,
    val bestMonths: String,
    val startsFrom: String,
    val permit: String?,
)

object Curated {
    private fun p(lat: Double, lng: Double) = LatLng(lat, lng)

    val permits = listOf(
        PermitRule(
            id = "rohtang",
            title = "Rohtang Pass vehicle permit",
            who = Who.EVERYONE,
            summary = "Vehicles going up to Rohtang Pass for sightseeing need an online permit: ₹550 (₹500 permit + ₹50 congestion charge). " +
                "The daily quota is small and slots open at 10 AM and 4 PM, usually for the next day. " +
                "Going to Lahaul through the Atal Tunnel needs no Rohtang permit.",
            howTo = "Book online with the vehicle's RC, PUC and a photo ID; carry a printout.",
            officialUrl = "https://rohtangpermits.hp.gov.in/",
            areas = listOf(p(32.3716, 77.2466) to 10.0),
        ),
        PermitRule(
            id = "hampta",
            title = "Hampta Pass trek permit",
            who = Who.EVERYONE,
            summary = "Trekkers crossing Hampta Pass register on the same Kullu permit portal as Rohtang.",
            howTo = "Apply online before the trek (most trek operators do this for you).",
            officialUrl = "https://rohtangpermits.hp.gov.in/",
            areas = listOf(p(32.2690, 77.3700) to 8.0),
        ),
        PermitRule(
            id = "chardham",
            title = "Char Dham registration",
            who = Who.EVERYONE,
            summary = "Registration is mandatory and free for Kedarnath, Badrinath, Gangotri, Yamunotri and Hemkund Sahib. " +
                "Carry the registration slip (QR code) and your ID. The temples close for winter, usually around Diwali–Bhai Dooj, and reopen in late April or May.",
            howTo = "Register on the Tourist Care Uttarakhand website or app, or at counters on the route.",
            officialUrl = "https://registrationandtouristcare.uk.gov.in/",
            areas = listOf(
                p(30.7352, 79.0669) to 8.0, // Kedarnath
                p(30.7433, 79.4938) to 6.0, // Badrinath
                p(30.9947, 78.9398) to 5.0, // Gangotri
                p(31.0140, 78.4600) to 6.0, // Yamunotri
                p(30.6987, 79.6145) to 5.0, // Hemkund Sahib
            ),
        ),
        PermitRule(
            id = "vof",
            title = "Valley of Flowers entry permit",
            who = Who.EVERYONE,
            summary = "A Forest Department permit, valid for 3 days, is needed to enter the park. " +
                "Open 1 June to 31 October; entry 7 AM–2 PM, everyone out by 5 PM. No overnight stay inside: people stay in Ghangaria.",
            howTo = "Buy it at the forest check post near Ghangaria (online booking is also offered). Carry a photo ID.",
            officialUrl = null,
            areas = listOf(p(30.7280, 79.6050) to 5.0),
        ),
        PermitRule(
            id = "gangotri-np",
            title = "Gangotri National Park permit (Gaumukh, Tapovan)",
            who = Who.EVERYONE,
            summary = "Trekking to Gaumukh needs a Forest Department permit: ₹150 for Indians, ₹600 for foreigners, valid 2 days, " +
                "with a cap of 150 trekkers a day. Tapovan also needs a registered guide. The park is open April to November.",
            howTo = "Apply online through Uttarkashi's single-window system, or at the forest office in Uttarkashi or Gangotri.",
            officialUrl = null,
            areas = listOf(p(30.9450, 79.0550) to 8.0),
        ),
        PermitRule(
            id = "govind",
            title = "Govind Wildlife Sanctuary entry (Kedarkantha, Har Ki Dun)",
            who = Who.EVERYONE,
            summary = "Treks around Sankri are inside Govind Pashu Vihar; a forest entry permit is needed and camping is allowed only at designated sites.",
            howTo = "Get it at the forest office in Sankri, or through your trek operator.",
            officialUrl = null,
            areas = listOf(p(31.0230, 78.1710) to 10.0, p(31.1500, 78.4100) to 12.0),
        ),
        PermitRule(
            id = "spiti-pap",
            title = "Protected Area Permit (upper Kinnaur, Spiti)",
            who = Who.FOREIGNERS,
            summary = "Foreign nationals need a Protected Area Permit beyond Jangi in Kinnaur and for Khab, Sumdo, Tabo, Dhankar, Kaza and nearby villages. " +
                "Indian citizens need no permit here.",
            howTo = "Apply in person at the DM/SDM offices in Shimla, Reckong Peo, Kaza, Keylong or Kullu with your passport and visa.",
            officialUrl = "https://hplahaulspiti.nic.in/",
            areas = listOf(
                p(31.8050, 78.6150) to 15.0, // Pooh, Khab
                p(31.8800, 78.6300) to 10.0, // Nako
                p(32.0600, 78.6300) to 12.0, // Sumdo
                p(32.0930, 78.3830) to 10.0, // Tabo
                p(32.0870, 78.2180) to 8.0, // Dhankar
                p(32.2270, 78.0720) to 12.0, // Kaza
            ),
        ),
        PermitRule(
            id = "niti",
            title = "Inner Line Permit (Niti valley)",
            who = Who.EVERYONE,
            summary = "The Niti valley near the Tibet border needs an inner line pass, for Indian citizens too.",
            howTo = "Apply to the District Magistrate's office in Chamoli (Gopeshwar) or at Joshimath before going.",
            officialUrl = null,
            areas = listOf(p(30.7830, 79.8560) to 15.0),
        ),
    )

    val seasonalRoads = listOf(
        SeasonalRoad("Rohtang Pass", p(32.3716, 77.2466), 15.0, 5, 11,
            "Usually open mid-May to late November. In winter take the Atal Tunnel to Lahaul instead."),
        SeasonalRoad("Kunzum Pass (Manali–Kaza road)", p(32.3964, 77.6340), 30.0, 7, 10,
            "Usually open June/July to October. In winter reach Spiti from the Shimla side through Kinnaur."),
        SeasonalRoad("Baralacha La (Manali–Leh road)", p(32.7580, 77.4220), 30.0, 6, 10,
            "First pass on the Leh road to close and the last to open; usually May/June to October."),
    )

    val treks = listOf(
        Trek("Triund", "HP", p(32.2604, 76.3571), "Easy", "1 day", 2850, "Mar–Jun, Sep–Dec", "McLeod Ganj / Dharamkot", null),
        Trek("Kheerganga", "HP", p(31.9930, 77.5120), "Easy–moderate", "1–2 days", 2950, "Apr–Nov", "Barshaini (Parvati valley)", null),
        Trek("Prashar Lake", "HP", p(31.7540, 77.1000), "Easy", "1–2 days", 2730, "All year (snow in winter)", "Baggi, near Mandi", null),
        Trek("Beas Kund", "HP", p(32.3710, 77.0930), "Easy–moderate", "3 days", 3700, "May–Oct", "Solang Nala, Manali", null),
        Trek("Bhrigu Lake", "HP", p(32.2930, 77.2280), "Moderate", "3–4 days", 4250, "May–Oct", "Gulaba, Manali", null),
        Trek("Hampta Pass", "HP", p(32.2690, 77.3700), "Moderate", "4–5 days", 4270, "Jun–Sep", "Jobra, Manali", "Permit on the Kullu (Rohtang) portal"),
        Trek("Chandratal", "HP", p(32.4750, 77.6170), "Easy", "Half day from the road", 4300, "Jun–Oct", "Batal / Chandratal road", null),
        Trek("Kedarkantha", "UT", p(31.0230, 78.1710), "Easy–moderate", "5–6 days", 3800, "Dec–Apr (snow trek)", "Sankri", "Govind sanctuary forest permit"),
        Trek("Har Ki Dun", "UT", p(31.1500, 78.4100), "Moderate", "6–7 days", 3566, "Apr–Jun, Sep–Dec", "Sankri / Taluka", "Govind sanctuary forest permit"),
        Trek("Nag Tibba", "UT", p(30.5830, 78.1430), "Easy", "2 days", 3022, "All year", "Pantwari", null),
        Trek("Tungnath–Chandrashila", "UT", p(30.4900, 79.2170), "Easy", "1 day", 4000, "Apr–Nov (snow in winter)", "Chopta", null),
        Trek("Valley of Flowers", "UT", p(30.7280, 79.6050), "Easy–moderate", "3–4 days", 3658, "Jul–Aug for flowers (open Jun–Oct)", "Govindghat / Pulna → Ghangaria", "Forest entry permit at Ghangaria"),
        Trek("Gaumukh", "UT", p(30.9260, 79.0820), "Moderate", "3 days", 4000, "May–Jun, Sep–Oct", "Gangotri", "Gangotri National Park permit (150/day)"),
    )

    /** Rules that cover a point. */
    fun permitsAt(at: LatLng): List<PermitRule> =
        permits.filter { r -> r.areas.any { (c, km) -> ItineraryPlanner.haversine(at, c) / 1000 <= km } }

    fun treksNear(at: LatLng, km: Double = 6.0): List<Trek> =
        treks.filter { ItineraryPlanner.haversine(at, it.at) / 1000 <= km }

    fun roadsNear(at: LatLng): List<SeasonalRoad> =
        seasonalRoads.filter { ItineraryPlanner.haversine(at, it.at) / 1000 <= it.radiusKm }

    fun isOpen(road: SeasonalRoad, month: Int) = month in road.openFrom..road.openTo

    /** Live road status from each state's disaster management authority. */
    fun roadStatusUrl(state: String): Pair<String, String> = when (state) {
        "UT" -> "Uttarakhand SDMA road status" to "https://usdma.uk.gov.in/"
        else -> "Himachal SDMA road status" to "https://hpsdma.nic.in/"
    }

    const val EMERGENCY = "Emergency 112 · State disaster helpline 1070 · District 1077"
}

private val MONTH_NAMES = listOf("Jan", "Feb", "Mar", "Apr", "May", "Jun", "Jul", "Aug", "Sep", "Oct", "Nov", "Dec")
fun monthName(m: Int) = MONTH_NAMES[(m - 1).coerceIn(0, 11)]

/** Current month (1–12) in India time, without a date library. */
@OptIn(ExperimentalTime::class)
fun currentMonthIst(): Int {
    val ms = Clock.System.now().toEpochMilliseconds() + 19_800_000L // +5:30
    val days = ms.floorDiv(86_400_000L)
    // Civil-from-days (Howard Hinnant).
    val z = days + 719_468
    val era = z.floorDiv(146_097L)
    val doe = z - era * 146_097
    val yoe = (doe - doe / 1460 + doe / 36_524 - doe / 146_096) / 365
    val doy = doe - (365 * yoe + yoe / 4 - yoe / 100)
    val mp = (5 * doy + 2) / 153
    return (if (mp < 10) mp + 3 else mp - 9).toInt()
}

/** Monsoon months, when landslides close hill roads most often. */
fun isMonsoon(month: Int) = month in 7..9
