package com.example.core.catalog

enum class MarketplaceModule(
    val id: String,
    val titleEn: String,
    val titleHi: String,
    val shortDescEn: String,
    val bookingModeDefault: String,
    val codAllowedByDefault: Boolean,
    val defaultCommissionPct: Double,
    val subcategories: List<String>,
    val supportedDurations: List<String>,
    val complianceNote: String
) {
    HUMAN_SERVICES(
        id = "human_services",
        titleEn = "Human Services",
        titleHi = "मानव सेवाएं और कामगार",
        shortDescEn = "Drivers, Helpers, Electricians, Plumbers, Nurses & Staff",
        bookingModeDefault = "REQUEST_OR_SCHEDULED",
        codAllowedByDefault = true,
        defaultCommissionPct = 10.0,
        subcategories = listOf(
            "Personal Drivers", "Full-time Drivers", "Part-time Drivers", "Temporary Drivers",
            "Domestic Helpers", "Housekeepers", "Cleaners", "Cooks", "Babysitters",
            "Patient Attendants", "Elderly Caregivers", "Gardeners", "Security Guards",
            "Electricians", "Plumbers", "Carpenters", "Painters", "AC Technicians",
            "Appliance Repair Technicians", "Mechanics", "Construction Workers", "Labourers",
            "Packers and Movers", "Delivery Workers", "Event Staff", "Photographers",
            "Videographers", "Makeup Artists", "Tutors", "Trainers",
            "Language Teachers", "Computer Instructors", "Fitness Coaches",
            "Pet-care Providers", "Local Guides", "Other Verified Professionals"
        ),
        supportedDurations = listOf("Hourly", "Half-Day", "Full-Day", "Weekly", "Monthly", "Part-Time", "Full-Time", "Custom"),
        complianceNote = "Requires verified identity & applicable trade/driving licences before verification badge is granted."
    ),
    PROPERTY(
        id = "property",
        titleEn = "Property & Venues",
        titleHi = "प्रॉपर्टी और किराया",
        shortDescEn = "Rooms, Flats, PG, Shops, Warehouses, Halls & Land",
        bookingModeDefault = "REQUEST_TO_BOOK",
        codAllowedByDefault = false,
        defaultCommissionPct = 5.0,
        subcategories = listOf(
            "Rooms", "Houses", "Flats", "Apartments", "PG Accommodation", "Hostels",
            "Hotels", "Homestays", "Villas", "Farmhouses", "Guest Houses",
            "Shops", "Offices", "Warehouses", "Godowns", "Industrial Spaces",
            "Meeting Rooms", "Conference Rooms", "Marriage Halls", "Event Venues",
            "Commercial Kitchens", "Parking Spaces", "Storage Spaces",
            "Agricultural Land", "Commercial Land"
        ),
        supportedDurations = listOf("Hourly (where lawful)", "Daily", "Weekly", "Monthly", "Yearly", "Long-Term"),
        complianceNote = "Owner authorization/ownership proof required. Rent agreements & state tenancy rules apply."
    ),
    VEHICLES(
        id = "vehicles",
        titleEn = "Vehicles",
        titleHi = "वाहन किराया और बिक्री",
        shortDescEn = "Cars, Bikes, EVs, Scooters, Trucks, Tempo & Tractors",
        bookingModeDefault = "REQUEST_TO_BOOK",
        codAllowedByDefault = false,
        defaultCommissionPct = 8.0,
        subcategories = listOf(
            "Cars", "Bikes", "Scooters", "Electric Vehicles", "Bicycles",
            "Buses", "Trucks", "Tempo Vehicles", "Commercial Vehicles", "Tractors",
            "Other Permitted Vehicles"
        ),
        supportedDurations = listOf("Hourly", "Full-Day", "Weekly", "Monthly", "Custom"),
        complianceNote = "Valid RC, Insurance, PUC, and commercial permits (for yellow-board/transport) required by Motor Vehicles Act."
    ),
    MACHINERY(
        id = "machinery",
        titleEn = "Machinery & Equipment",
        titleHi = "मशीनरी और उपकरण",
        shortDescEn = "JCB, Excavators, Tractors, Generators, Cameras & Tools",
        bookingModeDefault = "REQUEST_TO_BOOK",
        codAllowedByDefault = false,
        defaultCommissionPct = 7.5,
        subcategories = listOf(
            "JCB", "Excavators", "Tractors", "Harvesters", "Agricultural Machines",
            "Generators", "Construction Equipment", "Industrial Equipment", "Welding Machines",
            "Cameras", "Lenses", "Audio Equipment", "Event Equipment",
            "Furniture", "Medical Equipment", "Tools", "Other Rentable Assets"
        ),
        supportedDurations = listOf("Hourly", "Half-Day", "Full-Day", "Weekly", "Monthly"),
        complianceNote = "Specify operator availability, transport charges, maintenance responsibility, and security deposit."
    ),
    BUY_SELL(
        id = "buy_sell",
        titleEn = "Buy & Sell Goods",
        titleHi = "नया और पुराना सामान",
        shortDescEn = "Mobiles, Laptops, Furniture, Appliances & Business Gear",
        bookingModeDefault = "INSTANT",
        codAllowedByDefault = true,
        defaultCommissionPct = 6.0,
        subcategories = listOf(
            "Mobiles", "Computers", "Laptops", "Electronics", "Home Appliances",
            "Furniture", "Clothing", "Footwear", "Books", "Home and Kitchen",
            "Sports Equipment", "Baby Products", "Agricultural Equipment",
            "Vehicle Accessories", "Construction Materials", "Business Equipment",
            "Other Lawful Goods"
        ),
        supportedDurations = listOf("One-Time Purchase"),
        complianceNote = "Prohibited items (weapons, counterfeit, prescription drugs, illegal goods) strictly blocked."
    ),
    DELIVERY_LOGISTICS(
        id = "delivery",
        titleEn = "Delivery & Logistics",
        titleHi = "डिलीवरी और ट्रांसपोर्ट",
        shortDescEn = "Parcels, Mini Truck, Packers & Movers, Agri Transport",
        bookingModeDefault = "REQUEST_TO_BOOK",
        codAllowedByDefault = true,
        defaultCommissionPct = 12.0,
        subcategories = listOf(
            "Local Delivery", "Parcel Delivery", "Goods Transportation",
            "Packers and Movers", "House Shifting", "Office Shifting",
            "Mini Truck Booking", "Truck Booking", "Furniture Transport",
            "Agricultural Goods Transport", "Other Lawful Logistics"
        ),
        supportedDurations = listOf("Single Trip", "Scheduled Pickup"),
        complianceNote = "Requires pickup/drop address, weight/dimensions, and 4-digit OTP delivery confirmation."
    ),
    EDUCATION(
        id = "education",
        titleEn = "Education",
        titleHi = "शिक्षा और प्रशिक्षण",
        shortDescEn = "Home & Online Tutors, Music, Dance, Coding, Driving",
        bookingModeDefault = "SCHEDULED",
        codAllowedByDefault = false,
        defaultCommissionPct = 10.0,
        subcategories = listOf(
            "Home Tutors", "Online Tutors", "Music Teachers", "Dance Instructors",
            "Sports Coaches", "Driving Instructors", "Coding Teachers"
        ),
        supportedDurations = listOf("Hourly", "Weekly", "Monthly", "Recurring"),
        complianceNote = "Verify educator credentials and driving school licence where applicable."
    ),
    HEALTHCARE(
        id = "healthcare",
        titleEn = "Healthcare & Care",
        titleHi = "स्वास्थ्य और देखभाल",
        shortDescEn = "Nurses, Physiotherapists, Home Care & Medical Rentals",
        bookingModeDefault = "REQUEST_TO_BOOK",
        codAllowedByDefault = false,
        defaultCommissionPct = 8.0,
        subcategories = listOf(
            "Verified Nurses", "Qualified Physiotherapists", "Home Healthcare Providers",
            "Patient Attendants", "Medical Equipment Rental", "Appointment Booking"
        ),
        supportedDurations = listOf("Hourly", "Half-Day", "Full-Day", "Monthly"),
        complianceNote = "Only qualified, registered medical/nursing professionals permitted; not for emergency trauma."
    ),
    EVENTS(
        id = "events",
        titleEn = "Events & Weddings",
        titleHi = "इवेंट और विवाह सेवाएं",
        shortDescEn = "Planners, Caterers, DJs, Decorators, Tents & Venues",
        bookingModeDefault = "REQUEST_TO_BOOK",
        codAllowedByDefault = false,
        defaultCommissionPct = 9.0,
        subcategories = listOf(
            "Wedding Planners", "Caterers", "DJs", "Decorators",
            "Tent Services", "Photographers", "Videographers", "Makeup Artists", "Event Venues"
        ),
        supportedDurations = listOf("Half-Day", "Full-Day", "Multi-Day"),
        complianceNote = "Noise/municipal permits and FSSAI compliance (for caterers) remain provider responsibility."
    ),
    PROFESSIONAL(
        id = "professional",
        titleEn = "Professional Services",
        titleHi = "पेशेवर सेवाएं",
        shortDescEn = "Lawyers, CAs, Architects, Engineers, Designers & Devs",
        bookingModeDefault = "SCHEDULED",
        codAllowedByDefault = false,
        defaultCommissionPct = 10.0,
        subcategories = listOf(
            "Lawyers", "Chartered Accountants", "Architects", "Engineers",
            "Designers", "Developers", "Translators", "Business Consultants"
        ),
        supportedDurations = listOf("Hourly", "Consultation", "Project Milestone"),
        complianceNote = "Bar Council / ICAI / COA registration required for regulated professions."
    ),
    AGRICULTURE(
        id = "agriculture",
        titleEn = "Agriculture",
        titleHi = "कृषि और खेती",
        shortDescEn = "Farm Labour, Tractor Operators, Land Rental & Cold Storage",
        bookingModeDefault = "REQUEST_TO_BOOK",
        codAllowedByDefault = true,
        defaultCommissionPct = 5.0,
        subcategories = listOf(
            "Farm Labour", "Tractor Operators", "Farm Equipment",
            "Agricultural Machinery", "Land Rental", "Cold Storage"
        ),
        supportedDurations = listOf("Hourly", "Full-Day", "Seasonal", "Monthly"),
        complianceNote = "Support transparent operator charges, diesel/fuel terms, and cold-storage temperature logs."
    ),
    DAILY_NEEDS(
        id = "daily_needs",
        titleEn = "Daily Needs",
        titleHi = "दैनिक आवश्यकताएं",
        shortDescEn = "Laundry, Tailoring, Mobile/PC Repair & Local Grocery",
        bookingModeDefault = "INSTANT",
        codAllowedByDefault = true,
        defaultCommissionPct = 7.0,
        subcategories = listOf(
            "Laundry", "Dry Cleaning", "Tailoring", "Shoe Repair",
            "Mobile Repair", "Computer Repair", "Grocery Delivery", "Other Local Services"
        ),
        supportedDurations = listOf("Per Job", "Same-Day", "Recurring"),
        complianceNote = "COD eligible within local serviceable radius."
    ),
    RESTAURANTS(
        id = "restaurants",
        titleEn = "Hotels & Restaurants",
        titleHi = "होटल और रेस्टोरेंट",
        shortDescEn = "Hotels, Homestays, Restaurants, Table Booking, Thali & Tiffin",
        bookingModeDefault = "REQUEST_TO_BOOK",
        codAllowedByDefault = true,
        defaultCommissionPct = 8.0,
        subcategories = listOf(
            "Restaurants & Family Dining", "Table Booking", "Thali & Tiffin",
            "Cafes & Bakeries", "Hotels & Rooms", "Resorts & Villas",
            "Lodges & Dharmashalas", "Dhaba & Highway Food", "Banquet & Party Halls",
            "Cloud Kitchens", "Sweet Shops & Dairy"
        ),
        supportedDurations = listOf("Per Meal", "Table Slot (2 Hrs)", "Per Night", "Weekly Tiffin", "Monthly Tiffin"),
        complianceNote = "Food businesses must maintain valid FSSAI registration; hotels require guest ID check-in per local rules."
    ),
    BEAUTY_WELLNESS(
        id = "beauty_wellness",
        titleEn = "Salon, Beauty & Fitness",
        titleHi = "सैलून, ब्यूटी व फिटनेस",
        shortDescEn = "Salons, Barbers, Bridal Makeup, Mehndi, Spa, Yoga & Gym",
        bookingModeDefault = "REQUEST_TO_BOOK",
        codAllowedByDefault = true,
        defaultCommissionPct = 10.0,
        subcategories = listOf(
            "Men's Barber & Grooming", "Women's Beauty Parlour", "Bridal Makeup at Home",
            "Mehndi Artists", "Spa & Massage Therapy", "Yoga & Meditation Trainers",
            "Gym & Personal Trainers", "Skin & Hair Specialists"
        ),
        supportedDurations = listOf("Per Session", "Per Visit", "Package", "Monthly"),
        complianceNote = "Maintain hygiene, sealed kits, and qualified beautician/trainer credentials."
    ),
    AUTO_CARE_ROADSIDE(
        id = "auto_care",
        titleEn = "Auto Repair, EV & Roadside",
        titleHi = "वाहन रिपेयर, EV व रोडसाइड",
        shortDescEn = "Car/Bike Mechanics, Puncture, Towing, Car Wash & EV Charging",
        bookingModeDefault = "INSTANT",
        codAllowedByDefault = true,
        defaultCommissionPct = 9.0,
        subcategories = listOf(
            "24x7 Breakdown Towing", "Car Mechanics", "Bike & Scooter Mechanics",
            "Tyre Puncture & Replacement", "EV Charging Station", "Battery Jumpstart",
            "Doorstep Car & Bike Wash", "AC Gas Refill & Denting", "Fuel Emergency Delivery"
        ),
        supportedDurations = listOf("Per Job", "Per Visit", "Per kWh / Unit", "Per Km"),
        complianceNote = "Verify upfront inspection charges and towing per-km tariff before dispatch."
    ),
    SOLAR_TECH_SMART(
        id = "solar_tech",
        titleEn = "Solar, CCTV, Wi-Fi & Tech",
        titleHi = "सोलर, CCTV, Wi-Fi व टेक",
        shortDescEn = "Solar Rooftop, CCTV, Inverter, BroadBand, Smart Home & Motors",
        bookingModeDefault = "REQUEST_TO_BOOK",
        codAllowedByDefault = true,
        defaultCommissionPct = 8.0,
        subcategories = listOf(
            "Rooftop Solar Installation", "CCTV Camera Setup", "Inverter & Battery Service",
            "Wi-Fi & Broadband Setup", "Submersible & Borewell Motor", "RO Water Purifier Service",
            "AC & Fridge Repair", "Smart Lock & Home Automation"
        ),
        supportedDurations = listOf("Per Visit", "Per Installation", "Annual AMC"),
        complianceNote = "Provide warranty card and electrical safety test certificate on handover."
    );

    fun displayTitle(isHindi: Boolean): String = if (isHindi) titleHi else titleEn

    companion object {
        fun fromId(id: String): MarketplaceModule = entries.firstOrNull { it.id == id } ?: HUMAN_SERVICES
    }
}

enum class UserRole(val id: String, val label: String, val labelHi: String) {
    CUSTOMER("customer", "Customer", "ग्राहक"),
    SELLER("seller", "Seller", "विक्रेता"),
    SERVICE_PROVIDER("service_provider", "Service Provider", "सेवा प्रदाता"),
    PROPERTY_OWNER("property_owner", "Property Owner", "प्रॉपर्टी मालिक"),
    VEHICLE_OWNER("vehicle_owner", "Vehicle Owner", "वाहन मालिक"),
    EQUIPMENT_OWNER("equipment_owner", "Equipment Owner", "मशीन मालिक"),
    DELIVERY_PARTNER("delivery_partner", "Delivery Partner", "डिलीवरी पार्टनर"),
    BUSINESS_OWNER("business_owner", "Business Owner", "बिज़नेस मालिक"),
    ADMIN("admin", "Admin", "एडमिन");

    fun display(isHindi: Boolean): String = if (isHindi) labelHi else label
}

object MarketplaceCompliance {
    val prohibitedKeywords = listOf(
        "weapon", "gun", "ammunition", "explosive", "narcotic", "drug", "contraband",
        "counterfeit", "fake currency", "stolen", "ivory", "illegal"
    )

    fun containsProhibitedContent(text: String): String? {
        val lower = text.lowercase()
        return prohibitedKeywords.firstOrNull { lower.contains(it) }
    }

    data class LegalPolicySection(
        val id: String,
        val title: String,
        val summary: String
    )

    val editablePolicies = listOf(
        LegalPolicySection(
            "ecommerce",
            "Consumer Protection (E-Commerce) Rules, 2020",
            "Requires clear display of seller/provider legal identity, country of origin, transparent pre-payment fee breakdown, and 48-hour grievance acknowledgment."
        ),
        LegalPolicySection(
            "dpdp",
            "Digital Personal Data Protection Act (DPDP) & Privacy",
            "Phone numbers and identity documents are never exposed publicly. Masked communication & progressive collection apply."
        ),
        LegalPolicySection(
            "gst",
            "GST & Tax Deductions (TCS / TDS)",
            "Platform commission attracts applicable GST; e-commerce operators collect TCS under Section 52 CGST Act where thresholds apply. Review with qualified CA."
        ),
        LegalPolicySection(
            "payments",
            "RBI Payment Aggregator & Escrow Compliance",
            "Online payments, split settlements, and security deposits must route through RBI-authorized Payment Aggregators (e.g., Razorpay Route / Cashfree Easy Split). No unapproved stored-value wallet."
        ),
        LegalPolicySection(
            "rentals",
            "Property Tenancy & Motor Vehicles Act",
            "Property rentals require owner authorization & local tenancy compliance. Vehicle rentals require valid RC, insurance, and commercial permits where applicable."
        ),
        LegalPolicySection(
            "grievance",
            "Grievance Redressal & Dispute SLA",
            "All booking, refund, and delivery disputes are logged with audit trails in Disputes & Support Tickets for resolution by authorized administrators."
        )
    )
}
