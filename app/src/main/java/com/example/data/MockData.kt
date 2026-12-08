package com.example.data

import com.example.models.*

object MockData {
    val currentUser: User by lazy {
        User(
            id = "usr_current",
            name = "Dr. Mahmoud Behary",
            title = "Veterinary Surgeon & Clinic Director",
            specialty = "Small Animal Soft Tissue & Orthopedic Surgery",
            userType = UserType.SPECIALIST,
            clinicName = "Al-Shifa Advanced Veterinary Hospital",
            location = "Cairo, Egypt",
            avatarInitials = "MB",
            verificationStatus = VerificationStatus.VERIFIED,
            bio = "DVM, MSc Small Animal Surgery. Passionate about minimally invasive orthopedic procedures, clinical mentorship, and advancing veterinary medical standards across the Middle East & Africa.",
            experienceYears = 9,
            education = "Faculty of Veterinary Medicine, Cairo University (DVM 2017, MSc 2021)",
            skills = listOf(
                "TPLO Surgery",
                "Emergency Laparotomy",
                "Abdominal Ultrasound",
                "Fracture Plating",
                "Critical Care Monitoring",
                "Endoscopy"
            ),
            languages = listOf("English (Fluent)", "Arabic (Native)", "French (Basic)"),
            stats = UserStats(
                postsCount = 47,
                casesCount = 28,
                helpfulAnswers = 142,
                followersCount = 3840,
                followingCount = 420,
                reputationPoints = 2650
            ),
            badges = listOf(
                BadgeType.VERIFIED_VET,
                BadgeType.CASE_EXPERT,
                BadgeType.HELPFUL_VET,
                BadgeType.TRAINER,
                BadgeType.COMMUNITY_CONTRIBUTOR
            ),
            professionalBadges = listOf(
                ProfessionalBadge(
                    badgeId = "badge_vet_usr_current",
                    type = ProfessionalBadgeType.VERIFIED_VETERINARIAN,
                    publicTitleEn = ProfessionalBadgeType.VERIFIED_VETERINARIAN.titleEn,
                    publicTitleAr = ProfessionalBadgeType.VERIFIED_VETERINARIAN.titleAr,
                    status = ProfessionalBadgeStatus.ACTIVE,
                    issuingAuthorityOrInstitution = "Egyptian Veterinary Syndicate",
                    issuedAtMillis = 1_710_000_000_000L,
                    reviewerUid = "usr_owner"
                ),
                ProfessionalBadge(
                    badgeId = "badge_spec_usr_current",
                    type = ProfessionalBadgeType.VERIFIED_SPECIALIST,
                    publicTitleEn = ProfessionalBadgeType.VERIFIED_SPECIALIST.titleEn,
                    publicTitleAr = ProfessionalBadgeType.VERIFIED_SPECIALIST.titleAr,
                    status = ProfessionalBadgeStatus.ACTIVE,
                    issuingAuthorityOrInstitution = "Cairo University Faculty of Veterinary Medicine",
                    verifiedSpecialty = "Small Animal Soft Tissue & Orthopedic Surgery",
                    issuedAtMillis = 1_715_000_000_000L,
                    reviewerUid = "usr_owner"
                )
            ),
            verifiedSpecialties = listOf("Small Animal Soft Tissue & Orthopedic Surgery")
        )
    }

    val drAhmed: User by lazy {
        User(
            id = "usr_ahmed",
            name = "Dr. Ahmed El-Sayed",
            title = "Equine Sports Medicine & Surgery Consultant",
            specialty = "Equine Lameness & Colic Surgery",
            userType = UserType.SPECIALIST,
            clinicName = "Al-Fursan Equine Hospital",
            location = "Giza, Egypt",
            avatarInitials = "AE",
            verificationStatus = VerificationStatus.VERIFIED,
            bio = "12+ years in Thoroughbred & Arabian performance horse rehabilitation, arthroscopic interventions, and acute abdominal emergencies.",
            experienceYears = 12,
            education = "Mansoura University (DVM), Cambridge University (Equine Fellowship)",
            skills = listOf("Equine Colic", "Joint Arthroscopy", "Digital Thermography", "Regenerative Stem Cells"),
            stats = UserStats(postsCount = 62, casesCount = 41, helpfulAnswers = 210, followersCount = 5120, followingCount = 310, reputationPoints = 4100),
            badges = listOf(BadgeType.VERIFIED_VET, BadgeType.CASE_EXPERT, BadgeType.TRAINER),
            professionalBadges = listOf(
                ProfessionalBadge(
                    badgeId = "badge_vet_usr_ahmed",
                    type = ProfessionalBadgeType.VERIFIED_VETERINARIAN,
                    publicTitleEn = ProfessionalBadgeType.VERIFIED_VETERINARIAN.titleEn,
                    publicTitleAr = ProfessionalBadgeType.VERIFIED_VETERINARIAN.titleAr,
                    status = ProfessionalBadgeStatus.ACTIVE,
                    issuingAuthorityOrInstitution = "Egyptian Veterinary Syndicate",
                    issuedAtMillis = 1_700_000_000_000L,
                    reviewerUid = "usr_owner"
                ),
                ProfessionalBadge(
                    badgeId = "badge_fac_usr_ahmed",
                    type = ProfessionalBadgeType.UNIVERSITY_FACULTY,
                    publicTitleEn = ProfessionalBadgeType.UNIVERSITY_FACULTY.titleEn,
                    publicTitleAr = ProfessionalBadgeType.UNIVERSITY_FACULTY.titleAr,
                    status = ProfessionalBadgeStatus.ACTIVE,
                    issuingAuthorityOrInstitution = "Mansoura University",
                    faculty = "Faculty of Veterinary Medicine",
                    department = "Equine Medicine & Surgery",
                    academicPosition = "Associate Professor",
                    issuedAtMillis = 1_705_000_000_000L,
                    reviewerUid = "usr_owner"
                ),
                ProfessionalBadge(
                    badgeId = "badge_dist_usr_ahmed",
                    type = ProfessionalBadgeType.DISTINGUISHED_PROFESSIONAL,
                    publicTitleEn = ProfessionalBadgeType.DISTINGUISHED_PROFESSIONAL.titleEn,
                    publicTitleAr = ProfessionalBadgeType.DISTINGUISHED_PROFESSIONAL.titleAr,
                    status = ProfessionalBadgeStatus.ACTIVE,
                    issuingAuthorityOrInstitution = "VETO Distinguished Committee",
                    criteria = "National Equine Surgical Leadership & Published Case Series",
                    decisionRationale = "Recognized for pioneering equine arthroscopic training and peer mentorship.",
                    issuedAtMillis = 1_720_000_000_000L,
                    reviewerUid = "usr_committee"
                )
            )
        )
    }

    val drSara: User by lazy {
        User(
            id = "usr_sara",
            name = "Dr. Sara Mansour",
            title = "Head of Internal Medicine & Diagnostic Imaging",
            specialty = "Feline Medicine & Doppler Ultrasonography",
            userType = UserType.VETERINARIAN,
            clinicName = "Paws & Care Specialty Clinic",
            location = "Alexandria, Egypt",
            avatarInitials = "SM",
            verificationStatus = VerificationStatus.VERIFIED,
            bio = "Focusing on feline chronic renal disease, endocrine disorders, and advanced Doppler echocardiography.",
            experienceYears = 7,
            education = "Alexandria University DVM, ISFM Advanced Feline Medicine Certificate",
            skills = listOf("Feline Endocrinology", "Abdominal Doppler", "Echocardiography", "Chemotherapy Protocols"),
            stats = UserStats(postsCount = 38, casesCount = 19, helpfulAnswers = 98, followersCount = 2950, followingCount = 195, reputationPoints = 1840),
            badges = listOf(BadgeType.VERIFIED_VET, BadgeType.HELPFUL_VET),
            professionalBadges = listOf(
                ProfessionalBadge(
                    badgeId = "badge_vet_usr_sara",
                    type = ProfessionalBadgeType.VERIFIED_VETERINARIAN,
                    publicTitleEn = ProfessionalBadgeType.VERIFIED_VETERINARIAN.titleEn,
                    publicTitleAr = ProfessionalBadgeType.VERIFIED_VETERINARIAN.titleAr,
                    status = ProfessionalBadgeStatus.ACTIVE,
                    issuingAuthorityOrInstitution = "Egyptian Veterinary Syndicate",
                    issuedAtMillis = 1_708_000_000_000L,
                    reviewerUid = "usr_owner"
                ),
                ProfessionalBadge(
                    badgeId = "badge_spec_usr_sara",
                    type = ProfessionalBadgeType.VERIFIED_SPECIALIST,
                    publicTitleEn = ProfessionalBadgeType.VERIFIED_SPECIALIST.titleEn,
                    publicTitleAr = ProfessionalBadgeType.VERIFIED_SPECIALIST.titleAr,
                    status = ProfessionalBadgeStatus.ACTIVE,
                    issuingAuthorityOrInstitution = "ISFM",
                    verifiedSpecialty = "Feline Internal Medicine",
                    issuedAtMillis = 1_712_000_000_000L,
                    reviewerUid = "usr_owner"
                )
            ),
            verifiedSpecialties = listOf("Feline Internal Medicine")
        )
    }

    val drYoussef: User by lazy {
        User(
            id = "usr_youssef",
            name = "Dr. Youssef Tarek",
            title = "Bovine Herd Health & Reproduction Specialist",
            specialty = "Dairy Cattle Nutrition & Herd Medicine",
            userType = UserType.SPECIALIST,
            clinicName = "Delta Dairy Herd Solutions",
            location = "Tanta, Egypt",
            avatarInitials = "YT",
            verificationStatus = VerificationStatus.VERIFIED,
            bio = "Consultant for 15+ dairy facilities managing over 8,000 Holstein milking cows. Expertise in transition cow metabolic management and automated estrus detection.",
            experienceYears = 11,
            education = "Zagazig University DVM, MSc Bovine Reproduction",
            skills = listOf("Metabolic Profiles", "Embryo Transfer", "Mastitis Control", "Feed Formulation"),
            stats = UserStats(postsCount = 29, casesCount = 24, helpfulAnswers = 85, followersCount = 2100, followingCount = 150, reputationPoints = 1920),
            badges = listOf(BadgeType.VERIFIED_VET, BadgeType.COMMUNITY_CONTRIBUTOR)
        )
    }

    val drElena: User by lazy {
        User(
            id = "usr_elena",
            name = "Dr. Elena Rostova",
            title = "Veterinary Cardiologist & ICU Specialist",
            specialty = "Cardiology & Interventional Radiology",
            userType = UserType.SPECIALIST,
            clinicName = "Pet CardioCare Center",
            location = "Dubai, UAE",
            avatarInitials = "ER",
            verificationStatus = VerificationStatus.VERIFIED,
            bio = "Specializing in congenital canine heart defects, feline HCM staging, and emergency pericardiocentesis.",
            experienceYears = 14,
            education = "University of Zurich DVM, ECVIM-CA (Cardiology)",
            skills = listOf("Holter ECG Analysis", "Balloon Valvuloplasty", "Echocardiography", "CHF Management"),
            stats = UserStats(postsCount = 53, casesCount = 35, helpfulAnswers = 176, followersCount = 4400, followingCount = 280, reputationPoints = 3200),
            badges = listOf(BadgeType.VERIFIED_VET, BadgeType.CASE_EXPERT, BadgeType.TRAINER),
            professionalBadges = listOf(
                ProfessionalBadge(
                    badgeId = "badge_vet_usr_elena",
                    type = ProfessionalBadgeType.VERIFIED_VETERINARIAN,
                    publicTitleEn = ProfessionalBadgeType.VERIFIED_VETERINARIAN.titleEn,
                    publicTitleAr = ProfessionalBadgeType.VERIFIED_VETERINARIAN.titleAr,
                    status = ProfessionalBadgeStatus.ACTIVE,
                    issuingAuthorityOrInstitution = "UAE Veterinary Licensing Authority",
                    issuedAtMillis = 1_704_000_000_000L,
                    reviewerUid = "usr_owner"
                ),
                ProfessionalBadge(
                    badgeId = "badge_spec_usr_elena",
                    type = ProfessionalBadgeType.VERIFIED_SPECIALIST,
                    publicTitleEn = ProfessionalBadgeType.VERIFIED_SPECIALIST.titleEn,
                    publicTitleAr = ProfessionalBadgeType.VERIFIED_SPECIALIST.titleAr,
                    status = ProfessionalBadgeStatus.ACTIVE,
                    issuingAuthorityOrInstitution = "ECVIM-CA",
                    verifiedSpecialty = "Veterinary Cardiology",
                    issuedAtMillis = 1_710_000_000_000L,
                    reviewerUid = "usr_owner"
                ),
                ProfessionalBadge(
                    badgeId = "badge_dist_usr_elena",
                    type = ProfessionalBadgeType.DISTINGUISHED_PROFESSIONAL,
                    publicTitleEn = ProfessionalBadgeType.DISTINGUISHED_PROFESSIONAL.titleEn,
                    publicTitleAr = ProfessionalBadgeType.DISTINGUISHED_PROFESSIONAL.titleAr,
                    status = ProfessionalBadgeStatus.ACTIVE,
                    issuingAuthorityOrInstitution = "VETO Distinguished Committee",
                    criteria = "Interventional Cardiology Education & ICU Protocols",
                    decisionRationale = "Unanimous committee distinction for regional cardiology leadership.",
                    issuedAtMillis = 1_719_000_000_000L,
                    reviewerUid = "usr_committee"
                )
            ),
            verifiedSpecialties = listOf("Veterinary Cardiology")
        )
    }

    val drLayla: User by lazy {
        User(
            id = "usr_layla",
            name = "Dr. Layla Nour",
            title = "Avian & Exotic Wildlife Specialist",
            specialty = "Avian, Reptile & Exotic Wildlife Medicine",
            userType = UserType.SPECIALIST,
            clinicName = "Exotic Animal Medical Center",
            location = "Cairo, Egypt",
            avatarInitials = "LN",
            verificationStatus = VerificationStatus.VERIFIED,
            bio = "Specializing in companion avian medicine, micro-endoscopy, and exotic reptile metabolic diagnostics.",
            experienceYears = 7,
            education = "Faculty of Veterinary Medicine, Cairo University (DVM), MSc Exotic Animal Health",
            skills = listOf("Avian Anesthesia", "Reptile Venipuncture", "Endoscopic Surgery", "Beak Reconstruction"),
            stats = UserStats(postsCount = 31, casesCount = 22, helpfulAnswers = 94, followersCount = 2450, followingCount = 180, reputationPoints = 2100),
            badges = listOf(BadgeType.VERIFIED_VET, BadgeType.HELPFUL_VET)
        )
    }

    val sampleReferences: List<Reference> by lazy {
        listOf(
            Reference(
                id = "ref_1",
                title = "2024 ISFM Consensus Guidelines on the Management of Feline Chronic Kidney Disease",
                authors = "Sparkes, A. H., Caney, S., Chalhoub, S., et al.",
                journalOrBook = "Journal of Feline Medicine and Surgery",
                publicationYear = 2024,
                doi = "10.1177/1098612X24110982",
                url = "https://doi.org/10.1177/1098612X24110982"
            ),
            Reference(
                id = "ref_2",
                title = "Small Animal Critical Care Medicine (3rd Edition)",
                authors = "Silverstein, D. C. & Hopper, K.",
                journalOrBook = "Elsevier Saunders",
                publicationYear = 2023,
                url = "https://www.sciencedirect.com/book/9780323764698"
            ),
            Reference(
                id = "ref_3",
                title = "Evidence-Based Treatment Protocols for Severe Canine Parvoviral Enteritis",
                authors = "Goddard, A. & Leisewitz, A. L.",
                journalOrBook = "Veterinary Clinics of North America: Small Animal Practice",
                publicationYear = 2022,
                doi = "10.1016/j.cvsm.2022.01.004"
            )
        )
    }

    val initialPosts: List<Post> by lazy {
        listOf(
        Post(
            id = "post_1",
            author = drSara,
            timestamp = "2 hours ago",
            title = "Clinical Pearl: Managing Hypokalemia in Feline Chronic Kidney Disease (CKD)",
            content = "Hypokalemia is often under-recognized in IRIS Stage 2 & 3 CKD cats until severe polymyopathy and cervical ventroflexion manifest. \n\nWhen potassium drops below 3.5 mEq/L, we initiate oral Potassium Gluconate (2–4 mEq/cat/day divided) rather than waiting. Noticeable improvement in appetite, renal perfusion, and systemic muscle tone is observed within 48-72 hours.\n\nWhat is your go-to oral potassium formulation, and do you monitor blood pressure simultaneously?",
            postType = PostType.CLINICAL_DISCUSSION,
            hashtags = listOf("FelineMedicine", "InternalMedicine", "VeterinaryNephrology", "ClinicalPearl"),
            category = "Internal Medicine",
            references = listOf(sampleReferences[0]),
            likesCount = 64,
            commentsCount = 18,
            sharesCount = 9,
            isLiked = true,
            isSaved = true,
            comments = listOf(
                Comment(
                    id = "c_1",
                    author = currentUser,
                    content = "Excellent reminder Dr. Sara. We routinely check systolic BP with Doppler during each potassium reassessment—hypokalemic cats often have concurrent systemic hypertension.",
                    timestamp = "1 hour ago",
                    likesCount = 12
                ),
                Comment(
                    id = "c_2",
                    author = drElena,
                    content = "Agree completely! Also remember to calculate fractional excretion of potassium if refractory to supplementation.",
                    timestamp = "45 mins ago",
                    likesCount = 5
                )
            )
        ),
        Post(
            id = "post_poll_1",
            author = drElena,
            timestamp = "4 hours ago",
            title = "Clinical Poll: First-Line Antihypertensive in Canine Systemic Hypertension",
            content = "In non-azotemic canine patients presenting with persistent Systolic Blood Pressure > 170 mmHg without active target organ damage, which class of agent do you prescribe as your primary monotherapy?",
            postType = PostType.POLL,
            hashtags = listOf("Cardiology", "Hypertension", "Pharmacology", "Poll"),
            category = "Cardiology",
            pollOptions = listOf(
                PollOption("po_1", "Amlodipine Besylate (0.1 - 0.5 mg/kg PO SID)", votesCount = 68, isVotedByMe = true),
                PollOption("po_2", "ACE Inhibitor: Benazepril / Enalapril (0.5 mg/kg BID)", votesCount = 42, isVotedByMe = false),
                PollOption("po_3", "Telmisartan ARB (1.0 mg/kg PO SID)", votesCount = 55, isVotedByMe = false),
                PollOption("po_4", "Hydralazine / Sildenafil combination", votesCount = 11, isVotedByMe = false)
            ),
            likesCount = 82,
            commentsCount = 24,
            sharesCount = 12,
            isLiked = true,
            isSaved = false
        ),
        Post(
            id = "post_2",
            author = currentUser,
            timestamp = "5 hours ago",
            title = "Surgical Video Breakdown: Tension-Free Closure for Large Canine Flank Fibrosarcoma",
            content = "Successfully resected a 9cm low-grade subcutaneous fibrosarcoma in an 8-year-old Golden Retriever with 3cm lateral margins and one fascial plane deep.\n\nKey surgical steps:\n1. Pre-operative skin mobility mapping.\n2. Subdermal plexus rotational flap from the lateral fold of the flank.\n3. Walking sutures with 3-0 PDS to reduce dead space.\n4. Closed-suction Jackson-Pratt drain placed for 72 hours.\n\nHistopathology clean margins confirmed. Healing uneventfully with zero seroma formation.",
            postType = PostType.EDUCATIONAL,
            hashtags = listOf("Surgery", "SurgicalOncology", "CanineMedicine", "ReconstructiveSurgery"),
            category = "Surgery",
            likesCount = 128,
            commentsCount = 34,
            sharesCount = 21,
            isLiked = false,
            isSaved = true,
            comments = listOf(
                Comment(
                    id = "c_3",
                    author = drAhmed,
                    content = "Brilliant flap geometry Dr. Mahmoud! Did you notice any distal tip ischemic discoloration during the first 48 hours?",
                    timestamp = "3 hours ago",
                    likesCount = 8
                )
            )
        ),
        Post(
            id = "post_3",
            author = drYoussef,
            timestamp = "Yesterday",
            title = "Bovine Subclinical Ketosis: Blood BHB vs Urine Acetoacetate Dipsticks",
            content = "In our latest herd screen of 240 transition Holstein cows (days 5–21 post-calving), handheld blood beta-hydroxybutyrate (BHB) meters identified 18.5% subclinical ketosis (BHB ≥ 1.2 mmol/L), whereas urine test strips missed over 40% of early cases due to low sensitivity in mild ketonuria.\n\nEarly oral propylene glycol (300g BID for 3 days) + Vitamin B12 prevented displaced abomasum in 92% of positive cows.",
            postType = PostType.RESEARCH_DISCUSSION,
            hashtags = listOf("BovineMedicine", "DairyHealth", "HerdMedicine", "MetabolicDisorders"),
            category = "Large Animal",
            likesCount = 89,
            commentsCount = 15,
            sharesCount = 14,
            isLiked = false,
            isSaved = false
        )
    ) }

    val initialClinicalCases: List<ClinicalCase> by lazy {
        listOf(
        ClinicalCase(
            id = "CASE #1024",
            title = "Acute Hemorrhagic Enteritis & Severe Leukopenia in 6-Month German Shepherd",
            author = currentUser,
            timestamp = "3 hours ago",
            species = Species.CANINE,
            breed = "German Shepherd Dog",
            age = "6 months",
            sex = "Male (Intact)",
            weight = "18.4 kg",
            chiefComplaint = "Severe projectile vomiting, foul-smelling bloody diarrhea, lethargy, and anorexia for 36 hours.",
            medicalHistory = "Incomplete puppy vaccination series (only received 1st booster at 8 weeks). Outdoor farm environment.",
            clinicalSigns = listOf(
                "Profuse bloody diarrhea (melena/hematochezia)",
                "Persistent non-productive retching",
                "Severe dehydration (estimated 8-9%)",
                "Hypothermic (37.2°C / 98.9°F)",
                "Tachycardia (160 bpm), weak femoral pulses",
                "Prolonged CRT > 3.0 seconds, pale tacky mucous membranes"
            ),
            physicalExamination = "Tense, splinted cranial abdomen with fluid-filled intestinal loops on gentle palpation. Severe depression, unresponsive to vocal commands. Cornea sunken with skin tenting > 4s.",
            laboratoryResults = "CBC: Marked Leukopenia (WBC: 1,400 /µL, Ref: 6,000-17,000), Severe Neutropenia with degenerative left shift (Bands: 18%), HCT: 54% (hemoconcentration).\n\nSerum Chem: Severe Hypokalemia (K+: 2.8 mmol/L), Hypoglycemia (Glucose: 52 mg/dL), Hypoalbuminemia (Albumin: 1.9 g/dL).\n\nFecal CPV Antigen Test: Strongly Positive.",
            imagingFindings = "Abdominal FAST Ultrasound: Marked mucosal corrugation in jejunum with fluid accumulation. Hyperechoic mesenteric fat. No mechanical obstructive foreign body or intussusception noted.",
            differentialDiagnosis = listOf(
                "Canine Parvovirus Enteritis (Primary)",
                "Intestinal Intussusception secondary to enteritis",
                "Acute Hemorrhagic Diarrhea Syndrome (AHDS)",
                "Salmonellosis / Clostridial Enterotoxemia",
                "Foreign Body Obstruction"
            ),
            finalDiagnosis = "Severe Canine Parvovirus Enteritis with Sepsis & Electrolyte Imbalance",
            treatmentApproach = "1. Resuscitation: IV Bolus Plasmalyte balanced crystalloid at 20 ml/kg over 20 min, then maintained at 2.5x maintenance with 40 mEq/L KCl & 5% Dextrose spike.\n2. Broad-spectrum antimicrobial coverage: IV Marbofloxacin + Ampicillin/Sulbactam.\n3. Antiemetics: Maropitant (Cerenia) 1 mg/kg IV SID + Ondansetron 0.5 mg/kg IV TID.\n4. Gastroprotection: Pantoprazole 1 mg/kg IV BID.\n5. Analgesia: Buprenorphine 0.02 mg/kg IV TID.\n6. Early Micro-enteral nutrition via Nasogastric Tube as soon as vomiting controlled (24h post-admission).",
            outcome = "Patient showed significant stabilization by Day 3. WBC rebounded to 8,200 /µL. Discharged on Day 5 eating Hill's i/d wet food.",
            discussionQuestion = "What is your clinical threshold for using Frozen Fresh Plasma vs. Synthetic Colloids (Hetastarch) when albumin falls below 1.5 g/dL in septic parvoviral pups?",
            timeline = listOf(
                CaseTimelineStep("Day 1 - Presentation & Resuscitation", "Admitted in hypovolemic shock (CRT 3s, temp 37.2C). IV fluid bolus, antiemetics, and antimicrobial therapy initiated.", "08:00 AM"),
                CaseTimelineStep("Day 2 - ICU Stabilization & NG Tube", "Vomiting subsided. Placed nasogastric tube for continuous trickle feeding of clinic recovery liquid diet.", "09:30 AM"),
                CaseTimelineStep("Day 3 - Hematology Rebound", "WBC climbed to 5,400 /uL. Potassium normalized to 4.1 mEq/L. Stool semi-formed.", "14:00 PM"),
                CaseTimelineStep("Day 5 - Full Resolution & Discharge", "Active, wagging tail, voluntary oral intake of Hill's i/d diet. Discharged with oral probiotics.", "11:00 AM")
            ),
            diagnosticAttachments = listOf(
                CaseDiagnosticAttachment("att_1", "Emergency CBC & Blood Gas Panel", "LAB_PANEL", "Severe leukopenia 1,400/uL, hypokalemia 2.8 mmol/L, metabolic acidosis pH 7.22"),
                CaseDiagnosticAttachment("att_2", "Abdominal AFAST Ultrasound Video", "ULTRASOUND", "Duodenal corrugation, localized peritoneal effusion in splenorenal view")
            ),
            references = listOf(sampleReferences[2]),
            dedicatedChatId = "chat_case_1024",
            hashtags = listOf("CanineParvo", "EmergencyCriticalCare", "InfectiousDisease", "CanineMedicine", "InternalMedicine"),
            likesCount = 92,
            commentsCount = 27,
            savesCount = 64,
            isLiked = true,
            isSaved = true,
            comments = listOf(
                Comment(
                    id = "cc_1",
                    author = drSara,
                    content = "We always favor Fresh Frozen Plasma (10-15 ml/kg over 4 hrs) because it replenishes critical antithrombin III and circulating antibodies, not just oncotic pressure.",
                    timestamp = "2 hours ago",
                    likesCount = 14
                ),
                Comment(
                    id = "cc_2",
                    author = drElena,
                    content = "Synthetic colloids carry renal injury risks in septic hypotensive patients. Plasma or concentrated canine albumin is vastly superior!",
                    timestamp = "1 hour ago",
                    likesCount = 9
                )
            )
        ),
        ClinicalCase(
            id = "CASE #1025",
            title = "Severe Acute Colic with Cecal Tympany & Right Dorsal Displacement in Arabian Mare",
            author = drAhmed,
            timestamp = "1 day ago",
            species = Species.EQUINE,
            breed = "Purebred Arabian",
            age = "7 years",
            sex = "Female (Mare)",
            weight = "440 kg",
            chiefComplaint = "Violent pawing, rolling, sweating, looking at flank, and refractory pain despite 2 doses of IV Flunixin Meglumine.",
            medicalHistory = "Recent abrupt change to lush alfalfa hay 48 hours prior. No prior history of colic surgery.",
            clinicalSigns = listOf(
                "Heart Rate: 72 bpm (elevated, indicates severe pain)",
                "Respiratory Rate: 34 bpm",
                "Absence of borborygmi in right upper and lower quadrants",
                "Severe abdominal distension (bilateral ping on percussion)",
                "Sweating patches over neck and flanks"
            ),
            physicalExamination = "Nasogastric intubation yielded 4.5 liters of spontaneous brownish foul-smelling gastric reflux. Transrectal palpation revealed tightly distended band-like cecal base oriented craniodorsally towards the right body wall.",
            laboratoryResults = "Lactate (Blood): 3.8 mmol/L.\nPeritoneal Fluid Analysis: Clear straw colored, Total Protein: 2.2 g/dL, Lactate: 2.1 mmol/L (no evidence of strangulating ischemia yet).",
            imagingFindings = "Abdominal Ultrasonography: Right flank window showed large gas-distended viscus obscuring the liver margin. Wall thickness normal (3mm).",
            differentialDiagnosis = listOf(
                "Cecal Tympany / Impaction",
                "Right Dorsal Displacement of Large Colon (RDDLC)",
                "Large Colon Volvulus (early non-strangulating)",
                "Gastric Ulcer Syndrome"
            ),
            finalDiagnosis = "Right Dorsal Displacement of Large Colon with Cecal Meteorism",
            treatmentApproach = "Emergency exploratory laparotomy performed under general anesthesia. Colon decompressed, repositioned, and pelvic flexure enterotomy evacuated 35 kg of impaction.",
            outcome = "Post-op recovery was uneventful. Reflux ceased 12 hours post-surgery. Discharged on day 7.",
            discussionQuestion = "Do you attempt medical trocharization of the cecum in the field before referral, or immediately refer for surgical exploration?",
            hashtags = listOf("EquineMedicine", "Surgery", "ColicEmergency", "Gastroenterology"),
            likesCount = 118,
            commentsCount = 31,
            savesCount = 78,
            isLiked = true,
            isSaved = false
        )
    ) }

    val initialMentors: List<MentorProfile> by lazy {
        listOf(
        MentorProfile(
            id = "mentor_1",
            user = currentUser,
            specialty = "Small Animal Soft Tissue & Orthopedic Surgery",
            experienceYears = 9,
            isAvailable = true,
            isOnline = true,
            mentorshipAreas = listOf(
                MentorshipArea.SMALL_ANIMAL_SURGERY,
                MentorshipArea.CLINIC_MANAGEMENT
            ),
            aboutMentorship = "Offering 1-on-1 surgical case reviews, radiograph planning for fracture fixation, and guidance for junior surgeons transitioning into private hospital practice.",
            activeMenteesCount = 6,
            rating = 4.96
        ),
        MentorProfile(
            id = "mentor_2",
            user = drSara,
            specialty = "Internal Medicine & Diagnostic Ultrasound",
            experienceYears = 7,
            isAvailable = true,
            isOnline = true,
            mentorshipAreas = listOf(
                MentorshipArea.CLINICAL_PATHOLOGY,
                MentorshipArea.EMERGENCY_CRITICAL_CARE
            ),
            aboutMentorship = "Assisting interns and general practitioners with abdominal ultrasound image interpretation, complex endocrine workups, and feline medicine challenges.",
            activeMenteesCount = 8,
            rating = 4.92
        ),
        MentorProfile(
            id = "mentor_3",
            user = drAhmed,
            specialty = "Equine Sports Medicine & Lameness",
            experienceYears = 12,
            isAvailable = true,
            isOnline = false,
            mentorshipAreas = listOf(
                MentorshipArea.EQUINE_MEDICINE
            ),
            aboutMentorship = "Dedicated to mentoring young equine clinicians in field anesthesia, diagnostic nerve blocks, and lameness evaluation.",
            activeMenteesCount = 4,
            rating = 4.98
        )
    ) }

    val currentCaseOfTheWeek: CaseOfTheWeek by lazy {
        CaseOfTheWeek(
        id = "cow_w34",
        title = "The Mystery of the Collapsing Doberman: Exercise Intolerance & Gallop Rhythm",
        weekNumber = 34,
        species = Species.CANINE,
        breed = "Doberman Pinscher",
        age = "5 years",
        historyAndPresentation = "Presented for episodic syncope during fetch sessions. Owner reports 2-month history of nocturnal coughing and exercise intolerance.",
        vitalSigns = "HR: 180 bpm (irregularly irregular), RR: 42 bpm, Temp: 38.6°C, BP: 105/60 mmHg",
        abnormalFindings = listOf(
            "Grade III/VI systolic murmur over left apex with S3 gallop sound",
            "Frequent ventricular premature complexes (VPCs) on lead II ECG",
            "Mild pulmonary crackles bilaterally on thoracic auscultation"
        ),
        rewardReputation = 100,
        deadlineText = "Closes Sunday 23:59 UTC",
        submissionsCount = 14,
        submissions = listOf(
            DiagnosisSubmission(
                id = "sub_1",
                author = drElena,
                differentialDiagnosis = "Dilated Cardiomyopathy (DCM) - Stage B2 / Early C with Ventricular Arrhythmias",
                diagnosticPlan = "1. Echocardiogram (Left ventricular fractional shortening & Simpson's method of discs)\n2. 24-hour Holter Monitor (> 100 VPCs/24h diagnostic in Dobermans)\n3. Serum NT-proBNP & Cardiac Troponin I",
                treatmentApproach = "Pimobendan (0.25 mg/kg BID) + Sotalol (1.5-2 mg/kg BID) for ventricular arrhythmia control + ACE-inhibitor (Benazepril 0.5 mg/kg BID).",
                timestamp = "3 hours ago",
                upvotes = 28,
                isHelpfulAnswer = true
            )
        )
    ) }

    val initialMarketplaceListings: List<MarketplaceListing> by lazy {
        listOf(
        MarketplaceListing(
            id = "item_1",
            sellerId = drSara.id,
            sellerName = drSara.name,
            sellerType = SellerType.VETERINARIAN,
            sellerVerificationStatus = drSara.verificationStatus,
            title = "GE Logiq e NextGen Laptop Ultrasound System with 2 Probes",
            description = "High-end portable veterinary ultrasound unit in pristine condition. Includes 8C-RS Micro-Convex probe (small animal abdomen/cardio) and 12L-RS Linear Vascular probe (musculoskeletal, thyroid, superficial). Features pulsed wave Doppler, color flow, tissue harmonic imaging, and veterinary calculation packages.",
            price = 9800.0,
            currency = "EGP",
            isNegotiable = true,
            condition = EquipmentCondition.LIKE_NEW,
            category = MarketplaceCategory.ULTRASOUND,
            brand = "GE Healthcare",
            model = "Logiq e Vet Rev R7",
            manufacturingYear = 2022,
            location = "Cairo, Egypt",
            seller = drSara,
            datePosted = "2 days ago",
            brandModel = "GE Healthcare Logiq e Vet Rev R7",
            warrantyMonths = 6,
            contactPreference = "In-App Message or WhatsApp",
            isFeatured = true,
            isSaved = true,
            viewsCount = 380,
            savesCount = 28,
            inquiryCount = 6,
            status = ListingStatus.ACTIVE
        ),
        MarketplaceListing(
            id = "item_2",
            sellerId = currentUser.id,
            sellerName = currentUser.name,
            sellerType = SellerType.CLINIC,
            sellerVerificationStatus = currentUser.verificationStatus,
            title = "Mindray WATO EX-20 Vet Anesthesia Machine with Sevoflurane Vaporizer",
            description = "Complete veterinary anesthesia workstation with integrated ventilator, O2/Air flowmeters, scavenging interface, and Penlon Sigma Delta Sevoflurane key-filler vaporizer. Fully serviced and calibrated last month.",
            price = 4500.0,
            currency = "EGP",
            isNegotiable = false,
            condition = EquipmentCondition.USED,
            category = MarketplaceCategory.ANESTHESIA_EQUIPMENT,
            brand = "Mindray",
            model = "WATO EX-20 Vet",
            manufacturingYear = 2021,
            location = "Alexandria, Egypt",
            seller = currentUser,
            datePosted = "1 week ago",
            brandModel = "Mindray WATO EX-20 Vet",
            warrantyMonths = 3,
            contactPreference = "In-App Message",
            isFeatured = true,
            isSaved = false,
            viewsCount = 295,
            savesCount = 14,
            inquiryCount = 4,
            status = ListingStatus.ACTIVE
        ),
        MarketplaceListing(
            id = "item_3",
            sellerId = drAhmed.id,
            sellerName = drAhmed.name,
            sellerType = SellerType.VETERINARIAN,
            sellerVerificationStatus = drAhmed.verificationStatus,
            title = "Midmark VetPro 1000 Mobile Veterinary Dental Delivery System",
            description = "Self-contained mobile dental cart with oil-less air compressor, high-speed fiber-optic handpiece with water spray, low-speed motor, scaler, and 3-way air/water syringe. Excellent for feline & canine dental prophylaxis.",
            price = 3200.0,
            currency = "EGP",
            isNegotiable = true,
            condition = EquipmentCondition.LIKE_NEW,
            category = MarketplaceCategory.DENTAL_EQUIPMENT,
            brand = "Midmark",
            model = "VetPro 1000",
            manufacturingYear = 2023,
            location = "Giza, Egypt",
            seller = drAhmed,
            datePosted = "3 days ago",
            brandModel = "Midmark VetPro 1000",
            warrantyMonths = 12,
            contactPreference = "Phone Call or Direct Chat",
            isFeatured = false,
            isSaved = true,
            viewsCount = 180,
            savesCount = 19,
            inquiryCount = 3,
            status = ListingStatus.ACTIVE
        ),
        MarketplaceListing(
            id = "item_4",
            sellerId = currentUser.id,
            sellerName = currentUser.name,
            sellerType = SellerType.HOSPITAL,
            sellerVerificationStatus = currentUser.verificationStatus,
            title = "Synthes 2.7 / 3.5 mm Small Animal Locking Compression Bone Plating Set",
            description = "Full stainless steel autoclavable case containing titanium LCP plates (straight, T-plates, cuttable), locking screws, cortical screws, depth gauge, bending irons, and AO drill guides.",
            price = 1950.0,
            currency = "EGP",
            isNegotiable = false,
            condition = EquipmentCondition.NEW,
            category = MarketplaceCategory.SURGICAL_INSTRUMENTS,
            brand = "AO Synthes",
            model = "Vet LCP Standard Set",
            manufacturingYear = 2024,
            location = "Cairo, Egypt",
            seller = currentUser,
            datePosted = "4 days ago",
            brandModel = "AO Synthes Vet System",
            warrantyMonths = 24,
            contactPreference = "In-App Chat",
            isFeatured = false,
            isSaved = false,
            viewsCount = 420,
            savesCount = 32,
            inquiryCount = 8,
            status = ListingStatus.ACTIVE
        ),
        MarketplaceListing(
            id = "item_5",
            sellerId = drElena.id,
            sellerName = drElena.name,
            sellerType = SellerType.VERIFIED_VENDOR,
            sellerVerificationStatus = drElena.verificationStatus,
            title = "Rayence 14x17 Wireless Cesium DR X-Ray Flat Panel Detector",
            description = "High-DQE wireless digital radiography cassette. 3.5 lp/mm resolution, drop-resistant magnesium case, includes acquisition software laptop with veterinary DICOM PACS server.",
            price = 11500.0,
            currency = "EGP",
            isNegotiable = true,
            condition = EquipmentCondition.LIKE_NEW,
            category = MarketplaceCategory.X_RAY,
            brand = "Rayence",
            model = "Xmaru 1417 WCC",
            manufacturingYear = 2023,
            location = "Dubai, UAE",
            seller = drElena,
            datePosted = "5 days ago",
            brandModel = "Rayence Xmaru 1417 WCC",
            warrantyMonths = 12,
            contactPreference = "Email / In-App Message",
            isFeatured = true,
            isSaved = false,
            viewsCount = 510,
            savesCount = 45,
            inquiryCount = 11,
            status = ListingStatus.ACTIVE
        ),
        MarketplaceListing(
            id = "item_6",
            sellerId = drElena.id,
            sellerName = drElena.name,
            sellerType = SellerType.COMPANY,
            sellerVerificationStatus = VerificationStatus.VERIFIED,
            title = "Tuttnauer 2540M Manual Autoclave Chamber Sterilizer",
            description = "Reliable 19-liter medical autoclave sterilizer with automatic shut-off and double-safety door locking mechanism. Ideal for high-turnaround sterilization of veterinary surgical packs.",
            price = 2400.0,
            currency = "EGP",
            isNegotiable = false,
            condition = EquipmentCondition.EXCELLENT,
            category = MarketplaceCategory.AUTOCLAVES,
            brand = "Tuttnauer",
            model = "2540M Valueklave",
            manufacturingYear = 2022,
            location = "Cairo, Egypt",
            seller = drElena,
            datePosted = "1 week ago",
            brandModel = "Tuttnauer 2540M",
            warrantyMonths = 12,
            contactPreference = "In-App Chat",
            isFeatured = false,
            isSaved = false,
            viewsCount = 160,
            savesCount = 9,
            inquiryCount = 2,
            status = ListingStatus.ACTIVE
        ),
        MarketplaceListing(
            id = "item_7",
            sellerId = drSara.id,
            sellerName = drSara.name,
            sellerType = SellerType.VETERINARIAN,
            sellerVerificationStatus = drSara.verificationStatus,
            title = "IDEXX ProCyte Dx Hematology & Catalyst One Chemistry Analyzer Combo",
            description = "Complete in-house lab suite with laser flow cytometry 24-parameter CBC and comprehensive dry-slide clinical biochemistry. Includes all reagent starters, pipettes, and IDEXX VetLab Station controller.",
            price = 14200.0,
            currency = "EGP",
            isNegotiable = true,
            condition = EquipmentCondition.EXCELLENT,
            category = MarketplaceCategory.LABORATORY_ANALYZERS,
            brand = "IDEXX Laboratories",
            model = "ProCyte Dx + Catalyst One",
            manufacturingYear = 2022,
            location = "Cairo, Egypt",
            seller = drSara,
            datePosted = "3 days ago",
            brandModel = "IDEXX Lab Suite",
            warrantyMonths = 6,
            contactPreference = "In-App Message",
            isFeatured = true,
            isSaved = false,
            viewsCount = 340,
            savesCount = 38,
            inquiryCount = 7,
            status = ListingStatus.ACTIVE
        ),
        MarketplaceListing(
            id = "item_8",
            sellerId = drAhmed.id,
            sellerName = drAhmed.name,
            sellerType = SellerType.VETERINARIAN,
            sellerVerificationStatus = drAhmed.verificationStatus,
            title = "Olympus CX33 Trinocular Biological Microscope with HD Camera",
            description = "Plan achromatic optics 4x, 10x, 40x, 100x oil immersion objectives. Trinocular port fitted with 4K HDMI CMOS camera for cytopathology and fecal flotation review.",
            price = 1750.0,
            currency = "EGP",
            isNegotiable = true,
            condition = EquipmentCondition.GOOD,
            category = MarketplaceCategory.MICROSCOPES,
            brand = "Olympus",
            model = "CX33-TR4K",
            manufacturingYear = 2021,
            location = "Giza, Egypt",
            seller = drAhmed,
            datePosted = "6 days ago",
            brandModel = "Olympus CX33",
            warrantyMonths = 3,
            contactPreference = "In-App Chat",
            isFeatured = false,
            isSaved = false,
            viewsCount = 210,
            savesCount = 15,
            inquiryCount = 3,
            status = ListingStatus.ACTIVE
        ),
        MarketplaceListing(
            id = "item_9",
            sellerId = currentUser.id,
            sellerName = currentUser.name,
            sellerType = SellerType.CLINIC,
            sellerVerificationStatus = currentUser.verificationStatus,
            title = "SurgiVet Multi-Parameter Advisor Vital Signs Patient Monitor",
            description = "ECG, SpO2 (Nellcor), NIBP, Dual Temperature, and Respiration monitoring with rechargeable battery and veterinary clamp sensors.",
            price = 2100.0,
            currency = "EGP",
            isNegotiable = false,
            condition = EquipmentCondition.GOOD,
            category = MarketplaceCategory.PATIENT_MONITORING,
            brand = "Smiths Medical SurgiVet",
            model = "Advisor 3-Param",
            manufacturingYear = 2020,
            location = "Alexandria, Egypt",
            seller = currentUser,
            datePosted = "2 weeks ago",
            brandModel = "SurgiVet Advisor",
            warrantyMonths = 1,
            contactPreference = "In-App Chat",
            isFeatured = false,
            isSaved = false,
            viewsCount = 145,
            savesCount = 8,
            inquiryCount = 1,
            status = ListingStatus.PAUSED
        )
    ) }

    val initialTrainings: List<Training> by lazy {
        listOf(
        Training(
            id = "train_1",
            title = "Advanced Small Animal Laparoscopy & Minimally Invasive Surgery Workshop",
            trainer = currentUser,
            description = "Intensive 3-day practical wet-lab workshop covering laparoscopic ovariectomy, gastropexy, liver biopsy, cryptorchidectomy, and cystoscopy in dogs and cats. Each participant operates their own tower.",
            category = TrainingCategory.SURGERY,
            location = "Veto Surgical Skills Training Center, Cairo",
            isOnline = false,
            duration = "3 Days (24 CPD Hours)",
            seatsTotal = 14,
            seatsLeft = 3,
            price = 650.0,
            startDate = "Sep 15, 2026",
            endDate = "Sep 17, 2026",
            requirements = listOf(
                "Valid Veterinary Degree (DVM/BVM)",
                "Minimum 1 year general surgical experience",
                "Basic knowledge of surgical anatomy"
            ),
            learningObjectives = listOf(
                "Safely establish pneumoperitoneum with Veress needle and Hasson technique",
                "Perform 2-port laparoscopic ovariectomy with vessel sealing devices",
                "Master extracorporeal and intracorporeal endoscopic knot tying",
                "Troubleshoot laparoscopic equipment and intraoperative bleeding"
            ),
            certificateAvailable = true,
            cpdPoints = 24,
            rating = 4.95,
            reviewsCount = 42,
            isBooked = false,
            isSaved = true
        ),
        Training(
            id = "train_2",
            title = "Emergency Abdominal & Thoracic Ultrasound (AFAST / TFAST) Masterclass",
            trainer = drSara,
            description = "Master point-of-care ultrasound (POCUS) in trauma and critical emergencies. Learn targeted quadrant scanning for free fluid, pneumothorax, pulmonary edema (B-lines), and gallbladder halo sign.",
            category = TrainingCategory.EMERGENCY,
            location = "Live Online Masterclass + Virtual Simulator",
            isOnline = true,
            duration = "2 Weeks (8 Live Sessions)",
            seatsTotal = 30,
            seatsLeft = 8,
            price = 220.0,
            startDate = "Oct 02, 2026",
            endDate = "Oct 16, 2026",
            requirements = listOf(
                "Veterinary students in final years, interns, or practicing clinicians"
            ),
            learningObjectives = listOf(
                "Execute complete 4-quadrant AFAST scan within 3 minutes",
                "Identify slide sign, glide sign, and lung points for pneumothorax",
                "Perform US-guided abdominocentesis and thoracocentesis safely"
            ),
            certificateAvailable = true,
            cpdPoints = 16,
            rating = 4.88,
            reviewsCount = 67,
            isBooked = true,
            isSaved = false
        ),
        Training(
            id = "train_3",
            title = "Equine Lameness Diagnostic Anesthesia & Joint Injections Protocol",
            trainer = drAhmed,
            description = "Hands-on masterclass on equine diagnostic nerve blocks (palmar digital, abaxial sesamoid, low 4-point) and intra-articular therapies (PRP, IRAP, stem cell injection techniques).",
            category = TrainingCategory.EQUINE,
            location = "Al-Fursan Equine Clinic Wet Lab, Giza",
            isOnline = false,
            duration = "2 Days (16 CPD Hours)",
            seatsTotal = 10,
            seatsLeft = 2,
            price = 480.0,
            startDate = "Oct 20, 2026",
            endDate = "Oct 21, 2026",
            requirements = listOf(
                "Veterinarians with interest in equine sports medicine"
            ),
            learningObjectives = listOf(
                "Accurately interpret dynamic flexion tests",
                "Perform sterile perineural and intra-synovial local anesthetic blocks",
                "Avoid critical pitfalls and synovial sepsis"
            ),
            certificateAvailable = true,
            cpdPoints = 16,
            rating = 4.98,
            reviewsCount = 35,
            isBooked = false,
            isSaved = true
        )
    ) }

    val initialChats: List<Chat> by lazy {
        listOf(
        Chat(
            id = "chat_case_1024",
            type = ConversationType.CLINICAL_CASE,
            title = "CASE #1024 Discussion",
            subtitle = "Canine Parvovirus Sepsis Protocol",
            chatType = ChatType.CLINICAL_CASE,
            lastMessage = "Dr. Mahmoud: We just administered the fresh plasma infusion, capillary refill is down to 1.5s.",
            lastMessageTime = "10m ago",
            unreadCount = 2,
            isOnline = true,
            caseId = "CASE #1024",
            memberCount = 8,
            messages = listOf(
                Message("m1", "usr_sara", "Dr. Sara Mansour", "How is the puppy's blood glucose tracking after the dextrose CRI?", "11:15 AM", false),
                Message("m2", "usr_current", "Dr. Mahmoud Behary", "Stabilized at 98 mg/dL. Leukocyte count starting to recover.", "11:22 AM", true),
                Message("m3", "usr_elena", "Dr. Elena Rostova", "Keep a close eye on MAP blood pressure over the next 6 hours.", "11:30 AM", false)
            )
        ),
        Chat(
            id = "chat_sara",
            type = ConversationType.DIRECT,
            title = "Dr. Sara Mansour",
            subtitle = "Internal Medicine & Imaging",
            chatType = ChatType.PRIVATE,
            lastMessage = "Thanks for the TPLO feedback! I've sent the revised ultrasound clips to your email.",
            lastMessageTime = "35m ago",
            unreadCount = 0,
            isOnline = true,
            participantUser = drSara,
            messages = listOf(
                Message("m4", "usr_sara", "Dr. Sara", "Hi Dr. Mahmoud, did you review that gallbladder mucocele case?", "Yesterday", false),
                Message("m5", "usr_current", "Dr. Mahmoud", "Yes! Clear indication for cholecystectomy before rupture occurs.", "Yesterday", true),
                Message("m6", "usr_sara", "Dr. Sara", "Thanks for the TPLO feedback! I've sent the revised ultrasound clips to your email.", "35m ago", false)
            )
        ),
        Chat(
            id = "chat_group_surgeons",
            type = ConversationType.GROUP,
            title = "Middle East Veterinary Surgeons Club",
            subtitle = "34 Specialist Members",
            chatType = ChatType.GROUP,
            lastMessage = "Dr. Ahmed: Who is attending the WSAVA World Congress in October?",
            lastMessageTime = "2h ago",
            unreadCount = 5,
            isOnline = false,
            memberCount = 34,
            messages = listOf(
                Message("m7", "usr_ahmed", "Dr. Ahmed", "Who is attending the WSAVA World Congress in October?", "2h ago", false)
            )
        )
    ) }

    val initialNotifications: List<VetoNotification> by lazy {
        listOf(
        VetoNotification(
            id = "notif_1",
            title = "New Clinical Case Discussion",
            message = "Dr. Sara Mansour and 3 other veterinarians commented on your CASE #1024.",
            timestamp = "10 mins ago",
            type = NotificationType.COMMENT,
            isRead = false,
            referenceId = "CASE #1024"
        ),
        VetoNotification(
            id = "notif_2",
            title = "Training Workshop Booking",
            message = "Dr. Youssef Tarek booked a seat in your 'Small Animal Laparoscopy Workshop'.",
            timestamp = "1 hour ago",
            type = NotificationType.TRAINING_REMINDER,
            isRead = false,
            referenceId = "train_1"
        ),
        VetoNotification(
            id = "notif_3",
            title = "Marketplace Inquiry",
            message = "A verified clinic owner asked about your Mindray Anesthesia Machine.",
            timestamp = "3 hours ago",
            type = NotificationType.MARKETPLACE_OFFER,
            isRead = true,
            referenceId = "item_2"
        ),
        VetoNotification(
            id = "notif_4",
            title = "New Follower",
            message = "Dr. Elena Rostova (Veterinary Cardiologist) started following your clinical cases.",
            timestamp = "Yesterday",
            type = NotificationType.FOLLOW,
            isRead = true,
            referenceId = "usr_elena"
        )
    ) }
}
