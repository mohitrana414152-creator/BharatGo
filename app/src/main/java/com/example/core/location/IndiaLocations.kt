package com.example.core.location

import kotlin.math.atan2
import kotlin.math.cos
import kotlin.math.pow
import kotlin.math.sin
import kotlin.math.sqrt

enum class SearchRadius(val label: String, val labelHi: String, val km: Double?) {
    KM_1("1 km", "1 किमी", 1.0),
    KM_2("2 km", "2 किमी", 2.0),
    KM_5("5 km", "5 किमी", 5.0),
    KM_10("10 km", "10 किमी", 10.0),
    KM_25("25 km", "25 किमी", 25.0),
    KM_50("50 km", "50 किमी", 50.0),
    DISTRICT("Entire District", "पूरा ज़िला", null),
    STATE("Entire State", "पूरा राज्य", null),
    INDIA("Entire India", "पूरा भारत", null);

    fun display(isHindi: Boolean): String = if (isHindi) labelHi else label
}

data class IndiaLocationNode(
    val stateOrUt: String,
    val isUnionTerritory: Boolean,
    val district: String,
    val tehsil: String,
    val block: String,
    val cityOrVillage: String,
    val wardOrLocality: String,
    val pinCode: String,
    val latitude: Double,
    val longitude: Double
) {
    fun shortLabel(): String = "$cityOrVillage, $district"
    fun fullHierarchy(): String = "India → $stateOrUt → $district → $tehsil → $block → $cityOrVillage ($pinCode)"
}

object IndiaLocationDirectory {

    val allStatesAndUts: List<String> = listOf(
        // 28 States
        "Andhra Pradesh", "Arunachal Pradesh", "Assam", "Bihar", "Chhattisgarh",
        "Goa", "Gujarat", "Haryana", "Himachal Pradesh", "Jharkhand",
        "Karnataka", "Kerala", "Madhya Pradesh", "Maharashtra", "Manipur",
        "Meghalaya", "Mizoram", "Nagaland", "Odisha", "Punjab",
        "Rajasthan", "Sikkim", "Tamil Nadu", "Telangana", "Tripura",
        "Uttar Pradesh", "Uttarakhand", "West Bengal",
        // 8 Union Territories
        "Andaman and Nicobar Islands", "Chandigarh",
        "Dadra and Nagar Haveli and Daman and Diu", "Delhi (NCT)",
        "Jammu and Kashmir", "Ladakh", "Lakshadweep", "Puducherry"
    )

    val locations: List<IndiaLocationNode> = listOf(
        IndiaLocationNode("Andhra Pradesh", false, "Visakhapatnam", "Visakhapatnam Urban", "MVP Block", "Visakhapatnam", "MVP Colony", "530017", 17.7386, 83.3340),
        IndiaLocationNode("Andhra Pradesh", false, "Guntur", "Guntur East", "Guntur Block", "Guntur", "Brodipet", "522002", 16.3067, 80.4365),
        IndiaLocationNode("Andhra Pradesh", false, "NTR", "Vijayawada Urban", "Vijayawada Block", "Vijayawada", "Benz Circle", "520010", 16.5062, 80.6480),
        IndiaLocationNode("Arunachal Pradesh", false, "Papum Pare", "Itanagar", "Borump", "Itanagar", "Naharlagun Sector E", "791111", 27.0844, 93.6053),
        IndiaLocationNode("Assam", false, "Kamrup Metropolitan", "Dispur", "Rani Block", "Guwahati", "Zoo Road", "781024", 26.1445, 91.7362),
        IndiaLocationNode("Assam", false, "Dibrugarh", "Dibrugarh East", "Lahowal", "Dibrugarh", "Chowkidinghee", "786001", 27.4728, 94.9120),
        IndiaLocationNode("Bihar", false, "Patna", "Patna Sadar", "Phulwari", "Patna", "Kankarbagh", "800020", 25.5941, 85.1376),
        IndiaLocationNode("Bihar", false, "Gaya", "Gaya Town", "Bodh Gaya", "Gaya", "Civil Lines", "823001", 24.7914, 85.0002),
        IndiaLocationNode("Bihar", false, "Muzaffarpur", "Mushahri", "Mushahri", "Muzaffarpur", "Mithanpura", "842002", 26.1197, 85.3910),
        IndiaLocationNode("Chhattisgarh", false, "Bilaspur", "Bilaspur", "Bilha", "Bilaspur", "Vyapar Vihar", "495001", 22.0797, 82.1409),
        IndiaLocationNode("Chhattisgarh", false, "Raipur", "Raipur", "Dharsiwa", "Raipur", "Shankar Nagar", "492007", 21.2514, 81.6296),
        IndiaLocationNode("Chhattisgarh", false, "Durg", "Durg", "Durg Block", "Bhilai", "Civic Centre", "490006", 21.1938, 81.3509),
        IndiaLocationNode("Goa", false, "North Goa", "Tiswadi", "Tiswadi", "Panaji", "Miramar", "403001", 15.4909, 73.8278),
        IndiaLocationNode("Goa", false, "South Goa", "Salcete", "Salcete", "Margao", "Fatorda", "403602", 15.2832, 73.9862),
        IndiaLocationNode("Gujarat", false, "Ahmedabad", "Ahmedabad City", "Daskroi", "Ahmedabad", "Navrangpura", "380009", 23.0225, 72.5714),
        IndiaLocationNode("Gujarat", false, "Surat", "Surat City", "Choryasi", "Surat", "Adajan", "395009", 21.1702, 72.8311),
        IndiaLocationNode("Gujarat", false, "Rajkot", "Rajkot", "Lodhika", "Rajkot", "Kalawad Road", "360005", 22.3039, 70.8022),
        IndiaLocationNode("Haryana", false, "Gurugram", "Gurugram", "Sohna", "Gurugram", "DLF Phase 3", "122002", 28.4595, 77.0266),
        IndiaLocationNode("Haryana", false, "Hisar", "Hisar", "Hisar I", "Hisar", "Sector 14", "125001", 29.1492, 75.7217),
        IndiaLocationNode("Himachal Pradesh", false, "Bilaspur", "Sadar Bilaspur", "Ghumarwin", "Bilaspur (HP)", "Main Market", "174001", 31.3260, 76.7640),
        IndiaLocationNode("Himachal Pradesh", false, "Shimla", "Shimla Urban", "Mashobra", "Shimla", "Mall Road", "171001", 31.1048, 77.1734),
        IndiaLocationNode("Jharkhand", false, "Ranchi", "Ranchi", "Kanke", "Ranchi", "Lalpur", "834001", 23.3441, 85.3096),
        IndiaLocationNode("Jharkhand", false, "East Singhbhum", "Golmuri-cum-Jugsalai", "Potka", "Jamshedpur", "Bistupur", "831001", 22.8046, 86.2029),
        IndiaLocationNode("Karnataka", false, "Bengaluru Urban", "Bengaluru South", "Anekal", "Bengaluru", "Koramangala", "560034", 12.9352, 77.6245),
        IndiaLocationNode("Karnataka", false, "Mysuru", "Mysuru", "Nanjangud", "Mysuru", "Gokulam", "570002", 12.2958, 76.6394),
        IndiaLocationNode("Karnataka", false, "Dakshina Kannada", "Mangaluru", "Bantwal", "Mangaluru", "Hampankatta", "575001", 12.9141, 74.8560),
        IndiaLocationNode("Kerala", false, "Ernakulam", "Kanayannur", "Edappally", "Kochi", "MG Road", "682016", 9.9312, 76.2673),
        IndiaLocationNode("Kerala", false, "Thiruvananthapuram", "Thiruvananthapuram", "Kazhakoottam", "Thiruvananthapuram", "Technopark", "695581", 8.5241, 76.9366),
        IndiaLocationNode("Madhya Pradesh", false, "Indore", "Indore", "Mhow", "Indore", "Vijay Nagar", "452010", 22.7196, 75.8577),
        IndiaLocationNode("Madhya Pradesh", false, "Bhopal", "Huzur", "Phanda", "Bhopal", "MP Nagar", "462011", 23.2599, 77.4126),
        IndiaLocationNode("Madhya Pradesh", false, "Jabalpur", "Jabalpur", "Panagar", "Jabalpur", "Wright Town", "482002", 23.1815, 79.9864),
        IndiaLocationNode("Maharashtra", false, "Mumbai Suburban", "Andheri", "Andheri", "Mumbai", "Andheri West", "400053", 19.1364, 72.8296),
        IndiaLocationNode("Maharashtra", false, "Pune", "Pune City", "Haveli", "Pune", "Kothrud", "411038", 18.5074, 73.8077),
        IndiaLocationNode("Maharashtra", false, "Nagpur", "Nagpur Urban", "Hingna", "Nagpur", "Dharampeth", "440010", 21.1458, 79.0882),
        IndiaLocationNode("Maharashtra", false, "Nashik", "Nashik", "Igatpuri", "Nashik", "College Road", "422005", 19.9975, 73.7898),
        IndiaLocationNode("Manipur", false, "Imphal West", "Lamphelpat", "Imphal West I", "Imphal", "Thangal Bazar", "795001", 24.8170, 93.9368),
        IndiaLocationNode("Meghalaya", false, "East Khasi Hills", "Mylliem", "Mawphlang", "Shillong", "Police Bazar", "793001", 25.5788, 91.8933),
        IndiaLocationNode("Mizoram", false, "Aizawl", "Tlangnuam", "Tlangnuam", "Aizawl", "Zarkawt", "796007", 23.7271, 92.7176),
        IndiaLocationNode("Nagaland", false, "Kohima", "Kohima Sadar", "Jakhama", "Kohima", "PR Hill", "797001", 25.6751, 94.1086),
        IndiaLocationNode("Odisha", false, "Khordha", "Bhubaneswar", "Balianta", "Bhubaneswar", "Saheed Nagar", "751007", 20.2961, 85.8245),
        IndiaLocationNode("Odisha", false, "Cuttack", "Cuttack Sadar", "Tangi", "Cuttack", "Buxi Bazar", "753001", 20.4625, 85.8830),
        IndiaLocationNode("Punjab", false, "Ludhiana", "Ludhiana East", "Samrala", "Ludhiana", "Sarabha Nagar", "141001", 30.9010, 75.8573),
        IndiaLocationNode("Punjab", false, "Amritsar", "Amritsar II", "Verka", "Amritsar", "Ranjit Avenue", "143001", 31.6340, 74.8723),
        IndiaLocationNode("Rajasthan", false, "Jaipur", "Jaipur", "Sanganer", "Jaipur", "Malviya Nagar", "302017", 26.8549, 75.8243),
        IndiaLocationNode("Rajasthan", false, "Jodhpur", "Jodhpur", "Mandor", "Jodhpur", "Sardarpura", "342003", 26.2389, 73.0243),
        IndiaLocationNode("Rajasthan", false, "Udaipur", "Girwa", "Badgaon", "Udaipur", "Hiran Magri", "313002", 24.5854, 73.7125),
        IndiaLocationNode("Sikkim", false, "Gangtok", "Gangtok", "Ranka", "Gangtok", "MG Marg", "737101", 27.3314, 88.6138),
        IndiaLocationNode("Tamil Nadu", false, "Chennai", "Mylapore", "Chennai Corp", "Chennai", "T. Nagar", "600017", 13.0418, 80.2341),
        IndiaLocationNode("Tamil Nadu", false, "Coimbatore", "Coimbatore South", "Madukkarai", "Coimbatore", "RS Puram", "641002", 11.0168, 76.9558),
        IndiaLocationNode("Tamil Nadu", false, "Madurai", "Madurai South", "Thiruparankundram", "Madurai", "Anna Nagar", "625020", 9.9252, 78.1198),
        IndiaLocationNode("Telangana", false, "Hyderabad", "Shaikpet", "GHMC Central", "Hyderabad", "Banjara Hills", "500034", 17.4156, 78.4347),
        IndiaLocationNode("Telangana", false, "Warangal", "Hanamkonda", "Hasanparthy", "Warangal", "Kazipet", "506003", 17.9689, 79.5941),
        IndiaLocationNode("Tripura", false, "West Tripura", "Sadar", "Dukli", "Agartala", "Krishnanagar", "799001", 23.8315, 91.2868),
        IndiaLocationNode("Uttar Pradesh", false, "Lucknow", "Lucknow", "Chinhat", "Lucknow", "Gomti Nagar", "226010", 26.8467, 80.9462),
        IndiaLocationNode("Uttar Pradesh", false, "Varanasi", "Varanasi", "Kashi Vidyapeeth", "Varanasi", "Lanka", "221005", 25.3176, 82.9739),
        IndiaLocationNode("Uttar Pradesh", false, "Gautam Buddha Nagar", "Dadri", "Bisrakh", "Noida", "Sector 62", "201309", 28.6279, 77.3649),
        IndiaLocationNode("Uttar Pradesh", false, "Kanpur Nagar", "Kanpur", "Kalyanpur", "Kanpur", "Swaroop Nagar", "208002", 26.4499, 80.3319),
        IndiaLocationNode("Uttarakhand", false, "Dehradun", "Dehradun", "Raipur", "Dehradun", "Rajpur Road", "248001", 30.3165, 78.0322),
        IndiaLocationNode("Uttarakhand", false, "Nainital", "Haldwani", "Haldwani", "Haldwani", "Nainital Road", "263139", 29.2183, 79.5130),
        IndiaLocationNode("West Bengal", false, "Kolkata", "Kolkata", "KMC", "Kolkata", "Salt Lake Sector V", "700091", 22.5726, 88.3639),
        IndiaLocationNode("West Bengal", false, "Darjeeling", "Siliguri", "Matigara", "Siliguri", "Sevoke Road", "734001", 26.7271, 88.3953),
        // 8 Union Territories
        IndiaLocationNode("Andaman and Nicobar Islands", true, "South Andaman", "Port Blair", "Ferrargunj", "Port Blair", "Aberdeen Bazar", "744101", 11.6234, 92.7265),
        IndiaLocationNode("Chandigarh", true, "Chandigarh", "Chandigarh", "Chandigarh UT", "Chandigarh", "Sector 17", "160017", 30.7333, 76.7794),
        IndiaLocationNode("Dadra and Nagar Haveli and Daman and Diu", true, "Dadra and Nagar Haveli", "Silvassa", "Silvassa", "Silvassa", "Tokarkhada", "396230", 20.2763, 73.0083),
        IndiaLocationNode("Delhi (NCT)", true, "New Delhi", "Chanakyapuri", "NDMC", "New Delhi", "Connaught Place", "110001", 28.6315, 77.2167),
        IndiaLocationNode("Delhi (NCT)", true, "South Delhi", "Saket", "Hauz Khas", "New Delhi", "Saket", "110017", 28.5245, 77.2066),
        IndiaLocationNode("Jammu and Kashmir", true, "Srinagar", "Srinagar", "Srinagar", "Srinagar", "Lal Chowk", "190001", 34.0837, 74.7973),
        IndiaLocationNode("Jammu and Kashmir", true, "Jammu", "Jammu", "Marh", "Jammu", "Gandhi Nagar", "180004", 32.7266, 74.8570),
        IndiaLocationNode("Ladakh", true, "Leh", "Leh", "Leh", "Leh", "Main Bazar", "194101", 34.1526, 77.5771),
        IndiaLocationNode("Lakshadweep", true, "Lakshadweep", "Kavaratti", "Kavaratti", "Kavaratti", "Island Jetty", "682555", 10.5669, 72.6417),
        IndiaLocationNode("Puducherry", true, "Puducherry", "Puducherry", "Oulgaret", "Puducherry", "White Town", "605001", 11.9416, 79.8083)
    )

    fun defaultLocation(): IndiaLocationNode = locations.first { it.cityOrVillage == "Bilaspur" && it.stateOrUt == "Chhattisgarh" }

    fun search(query: String): List<IndiaLocationNode> {
        val q = query.trim().lowercase()
        if (q.isEmpty()) return locations
        return locations.filter {
            it.stateOrUt.lowercase().contains(q) ||
                it.district.lowercase().contains(q) ||
                it.tehsil.lowercase().contains(q) ||
                it.cityOrVillage.lowercase().contains(q) ||
                it.wardOrLocality.lowercase().contains(q) ||
                it.pinCode.contains(q)
        }
    }

    fun nearestLocation(lat: Double, lng: Double): IndiaLocationNode {
        return locations.minByOrNull { haversineKm(lat, lng, it.latitude, it.longitude) } ?: defaultLocation()
    }

    fun haversineKm(lat1: Double, lon1: Double, lat2: Double, lon2: Double): Double {
        val r = 6371.0
        val dLat = Math.toRadians(lat2 - lat1)
        val dLon = Math.toRadians(lon2 - lon1)
        val a = sin(dLat / 2).pow(2) +
            cos(Math.toRadians(lat1)) * cos(Math.toRadians(lat2)) * sin(dLon / 2).pow(2)
        val c = 2 * atan2(sqrt(a), sqrt(1 - a))
        return r * c
    }
}
