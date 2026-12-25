package com.example.data;

import java.util.ArrayList;
import java.util.Arrays;
import java.util.List;
import java.util.Locale;

public final class AgronomyKnowledge {

    public static class CultivationGuide {
        public final String crop;
        public final String season;
        public final String durationDays;
        public final String soil;
        public final String seedRatePerAcre;
        public final String spacing;
        public final String irrigation;
        public final String nutrients;
        public final String pestsAndDisease;
        public final String harvestTip;

        public CultivationGuide(String crop, String season, String durationDays, String soil,
                                String seedRatePerAcre, String spacing, String irrigation,
                                String nutrients, String pestsAndDisease, String harvestTip) {
            this.crop = crop;
            this.season = season;
            this.durationDays = durationDays;
            this.soil = soil;
            this.seedRatePerAcre = seedRatePerAcre;
            this.spacing = spacing;
            this.irrigation = irrigation;
            this.nutrients = nutrients;
            this.pestsAndDisease = pestsAndDisease;
            this.harvestTip = harvestTip;
        }
    }

    public static class FertilizerResult {
        public final double totalN;
        public final double totalP;
        public final double totalK;
        public final double dapKg;
        public final double ureaKg;
        public final double mopKg;
        public final double dapBags50Kg;
        public final double ureaBags45Kg;
        public final double mopBags50Kg;
        public final String splitSchedule;

        public FertilizerResult(double totalN, double totalP, double totalK,
                                double dapKg, double ureaKg, double mopKg, String splitSchedule) {
            this.totalN = totalN;
            this.totalP = totalP;
            this.totalK = totalK;
            this.dapKg = dapKg;
            this.ureaKg = ureaKg;
            this.mopKg = mopKg;
            this.dapBags50Kg = dapKg / 50.0;
            this.ureaBags45Kg = ureaKg / 45.0;
            this.mopBags50Kg = mopKg / 50.0;
            this.splitSchedule = splitSchedule;
        }
    }

    public static class IrrigationResult {
        public final double waterLitersPerCycle;
        public final double waterMmPerCycle;
        public final int intervalDays;
        public final String method;
        public final String guidance;

        public IrrigationResult(double waterLitersPerCycle, double waterMmPerCycle,
                                int intervalDays, String method, String guidance) {
            this.waterLitersPerCycle = waterLitersPerCycle;
            this.waterMmPerCycle = waterMmPerCycle;
            this.intervalDays = intervalDays;
            this.method = method;
            this.guidance = guidance;
        }
    }

    private AgronomyKnowledge() {
    }

    public static final String[] CALCULATOR_CROPS = {
            "Paddy (Rice)", "Wheat", "Cotton", "Maize", "Tomato",
            "Potato", "Chilli", "Sugarcane", "Groundnut", "Onion",
            "Soybean", "Mango"
    };

    public static final String[] SOIL_TYPES = {"Sandy", "Loamy", "Clay", "Black Cotton", "Red Soil"};
    public static final String[] FERTILITY_LEVELS = {"Low", "Medium", "High"};
    public static final String[] GROWTH_STAGES = {"Seedling", "Vegetative", "Flowering", "Fruiting / Grain Fill", "Maturity"};

    public static List<CultivationGuide> getAllGuides() {
        List<CultivationGuide> list = new ArrayList<>();
        list.add(new CultivationGuide("Paddy (Rice)", "Kharif & Rabi", "110–140 days",
                "Clay loam to silty clay, pH 5.5–6.5, good water retention.",
                "20–25 kg/acre (transplanted), 8–10 kg/acre (SRI).",
                "20 × 15 cm (conventional) or 25 × 25 cm (SRI).",
                "Keep 2–5 cm thin film of water until tillering; drain 10 days before harvest.",
                "NPK 48:24:16 kg/acre plus 2–4 tonnes FYM basal dose.",
                "Watch for blast, bacterial leaf blight, stem borer & BPH. Use pheromone traps.",
                "Harvest when 80–85% panicles turn golden yellow and grain moisture is ~20%."));
        list.add(new CultivationGuide("Wheat", "Rabi", "115–135 days",
                "Well-drained fertile loamy soil, pH 6.0–7.5.",
                "40–45 kg/acre (normal sowing).",
                "20–22.5 cm row-to-row spacing.",
                "5–6 irrigations at CRI (21 days), tillering, jointing, flowering, milk & dough stages.",
                "NPK 48:24:16 kg/acre; apply 50% N at sowing and 50% after first irrigation.",
                "Monitor yellow/brown rust and aphids. Treat seed before sowing.",
                "Harvest when grains are hard (12–14% moisture) and straw turns dry golden."));
        list.add(new CultivationGuide("Cotton", "Kharif", "150–180 days",
                "Deep black cotton soil or medium loams with proper drainage.",
                "0.9–1.2 kg/acre (Bt/hybrid) or 6–8 kg/acre (desi).",
                "90 × 60 cm or 120 × 60 cm depending on variety.",
                "Critical at squaring, flowering & boll development. Avoid waterlogging.",
                "NPK 40:20:20 kg/acre (split N in 3 equal doses at 30, 60, 90 DAS).",
                "Install pink bollworm pheromone traps & watch whitefly/jassids.",
                "Pick fully opened fluffy bolls during dry morning hours in 3–4 pickings."));
        list.add(new CultivationGuide("Maize", "Kharif, Rabi & Zaid", "90–115 days",
                "Deep, aerated sandy loam to silt loam, pH 6.0–7.5.",
                "7–8 kg/acre.",
                "60 × 20 cm (plant to plant 20 cm).",
                "Critical at knee-high, tasseling, silking & grain filling stages.",
                "NPK 48:24:20 kg/acre with zinc sulphate basal application if deficient.",
                "Scout weekly for Fall Armyworm whorl damage and leaf blight.",
                "Harvest when husks dry brown and grains show black layer at kernel base."));
        list.add(new CultivationGuide("Tomato", "Year-round (cool preferred)", "100–130 days",
                "Well-drained sandy loam rich in organic matter, pH 6.0–7.0.",
                "100–150 g/acre (nursery transplant).",
                "60–90 × 45–60 cm with bamboo/wire staking.",
                "Drip irrigation every 2–3 days. Avoid overhead wetting of foliage.",
                "NPK 40:25:25 kg/acre plus calcium-boron foliar support at fruit set.",
                "High vigilance for early/late blight, leaf curl virus, and fruit borer.",
                "Pick at breaker/pink stage for transport or full red for local sale."));
        list.add(new CultivationGuide("Potato", "Rabi", "90–120 days",
                "Loose, friable sandy loam, pH 5.5–6.5.",
                "600–800 kg certified seed tubers/acre.",
                "60 × 20 cm ridge planting with timely earthing up.",
                "Light frequent irrigation; keep ridges moist but not waterlogged.",
                "NPK 60:30:40 kg/acre plus 6 tonnes FYM.",
                "Late blight risk surges in cool misty weather — preventive spray advised.",
                "Stop irrigation 10–12 days before digging; cure tubers in shade."));
        list.add(new CultivationGuide("Chilli", "Kharif & Rabi", "150–180 days",
                "Well-drained black or red loamy soils, pH 6.0–7.5.",
                "150–250 g/acre (transplanted seedlings).",
                "60 × 45 cm or 90 × 45 cm under drip mulch.",
                "Light irrigation at 5–7 day intervals; sensitive to waterlogging.",
                "NPK 48:24:24 kg/acre split in 3–4 fertigation doses.",
                "Scout thrips, mites (leaf curl), anthracnose fruit rot & powdery mildew.",
                "Harvest green chillies regularly or fully dried red pods cleanly."));
        list.add(new CultivationGuide("Sugarcane", "Spring / Autumn / Adsali", "300–360 days",
                "Deep fertile loamy soil, pH 6.5–7.5.",
                "12,000–16,000 three-bud setts/acre.",
                "90–120 cm furrow spacing.",
                "Every 7–10 days in summer, 15–20 days in winter; drip saves 40% water.",
                "NPK 100:40:40 kg/acre plus green manuring.",
                "Watch early shoot borer, red rot & top borer. Use disease-free setts.",
                "Harvest when Brix reading reaches 18–20% and leaves begin yellowing."));
        list.add(new CultivationGuide("Groundnut", "Kharif & Rabi", "105–125 days",
                "Friable sandy loam with good drainage, pH 6.0–7.0.",
                "40–50 kg kernels/acre.",
                "30 × 10 cm (spreading types wider).",
                "Critical at flowering, pegging & pod filling; gypsum aids pod fill.",
                "NPK 10:20:16 kg/acre + 200 kg gypsum/acre at flowering.",
                "Control tikka leaf spot, collar rot & white grubs.",
                "Harvest when 70–80% pods show dark veined inner shell markings."));
        list.add(new CultivationGuide("Onion", "Kharif, Late Kharif & Rabi", "110–140 days",
                "Light sandy loam rich in humus, pH 6.0–7.2.",
                "3–4 kg/acre (transplanted nursery).",
                "15 × 10 cm on raised flat beds.",
                "Light irrigation every 5–8 days; withhold 15 days before harvest.",
                "NPK 40:20:20 kg/acre + sulphur for better pungency & storage.",
                "Purple blotch, stemphylium blight & thrips management are essential.",
                "Harvest when 50–70% tops fall naturally; dry bulbs before storage."));
        list.add(new CultivationGuide("Soybean", "Kharif", "90–110 days",
                "Well-drained fertile clay loam, pH 6.0–7.0.",
                "25–30 kg/acre (inoculated with Rhizobium).",
                "45 × 5–7 cm row spacing.",
                "Mostly rainfed; 1–2 protective irrigations at pod initiation if dry.",
                "NPK 12:24:12 kg/acre + Rhizobium/PSB seed culture.",
                "Monitor yellow mosaic virus, girdle beetle & pod borer.",
                "Harvest when 90–95% pods turn brown/tan and seeds rattle inside."));
        list.add(new CultivationGuide("Mango", "Perennial (Harvest Apr–Jul)", "Bearing from 4–5 yrs",
                "Deep well-drained alluvial or red loamy soil.",
                "Grafted saplings (~40 trees/acre at 10×10 m).",
                "10 × 10 m (normal) or 5 × 5 m (high-density).",
                "Irrigate every 10–15 days during fruit set and marble stage; dry pre-bloom.",
                "Mature tree: 1 kg N, 0.5 kg P, 1 kg K + 40 kg FYM/year.",
                "Watch mango hoppers, powdery mildew, anthracnose & fruit fly.",
                "Harvest with 1–2 cm stalk intact when shoulders rise above stem end."));
        return list;
    }

    public static FertilizerResult calculateFertilizer(String crop, double areaAcres,
                                                       String fertilityLevel, boolean isHectare) {
        double acres = isHectare ? areaAcres * 2.47105 : areaAcres;
        double[] baseNpk = getBaseNpkPerAcre(crop);
        double factor = 1.0;
        if ("Low".equalsIgnoreCase(fertilityLevel)) factor = 1.2;
        else if ("High".equalsIgnoreCase(fertilityLevel)) factor = 0.8;

        double targetN = baseNpk[0] * factor * acres;
        double targetP = baseNpk[1] * factor * acres;
        double targetK = baseNpk[2] * factor * acres;

        // Practical conversion:
        // DAP supplies 46% P2O5 and 18% N
        // Urea supplies 46% N
        // MOP supplies 60% K2O
        double dapKg = targetP / 0.46;
        double nFromDap = dapKg * 0.18;
        double remainingN = Math.max(0.0, targetN - nFromDap);
        double ureaKg = remainingN / 0.46;
        double mopKg = targetK / 0.60;

        String schedule = String.format(Locale.US,
                "• Basal (at sowing/planting): Full DAP (%.1f kg) + 50%% MOP (%.1f kg) + 33%% Urea (%.1f kg).\n"
                        + "• Vegetative (25–30 days): 34%% Urea (%.1f kg).\n"
                        + "• Flowering / Panicle (50–60 days): Remaining Urea (%.1f kg) + 50%% MOP (%.1f kg).",
                dapKg, mopKg * 0.5, ureaKg * 0.33,
                ureaKg * 0.34,
                ureaKg * 0.33, mopKg * 0.5);

        return new FertilizerResult(targetN, targetP, targetK, dapKg, ureaKg, mopKg, schedule);
    }

    private static double[] getBaseNpkPerAcre(String crop) {
        if (crop == null) return new double[]{40, 20, 20};
        switch (crop) {
            case "Paddy (Rice)": return new double[]{48, 24, 16};
            case "Wheat": return new double[]{48, 24, 16};
            case "Cotton": return new double[]{40, 20, 20};
            case "Maize": return new double[]{48, 24, 20};
            case "Tomato": return new double[]{40, 25, 25};
            case "Potato": return new double[]{60, 30, 40};
            case "Chilli": return new double[]{48, 24, 24};
            case "Sugarcane": return new double[]{100, 40, 40};
            case "Groundnut": return new double[]{10, 20, 16};
            case "Onion": return new double[]{40, 20, 20};
            case "Soybean": return new double[]{12, 24, 12};
            case "Mango": return new double[]{40, 20, 40};
            default: return new double[]{40, 20, 20};
        }
    }

    public static IrrigationResult calculateIrrigation(String crop, String soilType,
                                                       String growthStage, double areaAcres) {
        double baseMm = 35.0;
        String method = "Drip Irrigation";
        if ("Paddy (Rice)".equals(crop)) {
            baseMm = 50.0;
            method = "Alternate Wetting & Drying (AWD)";
        } else if ("Sugarcane".equals(crop)) {
            baseMm = 45.0;
            method = "Subsurface / Drip Furrow";
        } else if ("Wheat".equals(crop) || "Groundnut".equals(crop) || "Soybean".equals(crop)) {
            baseMm = 32.0;
            method = "Sprinkler Irrigation";
        } else if ("Tomato".equals(crop) || "Chilli".equals(crop) || "Onion".equals(crop) || "Potato".equals(crop)) {
            baseMm = 28.0;
            method = "Drip Irrigation with Mulch";
        }

        double stageFactor = 1.0;
        if ("Seedling".equals(growthStage)) stageFactor = 0.7;
        else if ("Flowering".equals(growthStage) || "Fruiting / Grain Fill".equals(growthStage)) stageFactor = 1.25;
        else if ("Maturity".equals(growthStage)) stageFactor = 0.65;

        int intervalDays = 6;
        double soilFactor = 1.0;
        if ("Sandy".equals(soilType)) {
            intervalDays = 3;
            soilFactor = 0.8;
        } else if ("Red Soil".equals(soilType)) {
            intervalDays = 4;
            soilFactor = 0.9;
        } else if ("Loamy".equals(soilType)) {
            intervalDays = 6;
            soilFactor = 1.0;
        } else if ("Clay".equals(soilType) || "Black Cotton".equals(soilType)) {
            intervalDays = 9;
            soilFactor = 1.15;
        }
        if ("Paddy (Rice)".equals(crop)) {
            intervalDays = Math.min(intervalDays, 4);
        }

        double mmPerCycle = baseMm * stageFactor * soilFactor;
        // 1 mm depth on 1 acre (4,046.86 m²) = 4,046.86 Liters
        double litersPerCycle = mmPerCycle * 4046.86 * areaAcres;
        if (method.contains("Drip")) {
            litersPerCycle *= 0.72; // Drip efficiency gain
        } else if (method.contains("Sprinkler")) {
            litersPerCycle *= 0.85;
        }

        String guidance = String.format(Locale.US,
                "Best window: 6:00–9:00 AM or after 5:00 PM. Adjust interval +2 days if district rainfall exceeds 15 mm.");

        return new IrrigationResult(litersPerCycle, mmPerCycle, intervalDays, method, guidance);
    }

    public static String getDiseaseAdvice(String rawLabel) {
        if (rawLabel == null) return "Consult a local agriculture officer for field confirmation.";
        String lower = rawLabel.toLowerCase(Locale.ROOT);
        if (lower.contains("healthy")) {
            return "Healthy foliage detected! Continue balanced NPK nutrition, proper spacing for airflow, and weekly scouting for early spots or pests.";
        }
        if (lower.contains("late_blight")) {
            return "• Urgent: Remove & destroy heavily blighted leaves immediately.\n• Avoid overhead watering and improve row ventilation.\n• Organic: Preventive copper hydroxide / Bordeaux mixture spray.\n• Chemical: Metalaxyl + Mancozeb or Cymoxanil + Mancozeb as per label instructions.";
        }
        if (lower.contains("early_blight") || lower.contains("target_spot") || lower.contains("septoria")) {
            return "• Prune lower infected leaves away from soil splash.\n• Apply mulch around stems to block fungal spores.\n• Spray Mancozeb or Azoxystrobin / Chlorothalonil at label dosage during cool morning hours.\n• Rotate crops next season.";
        }
        if (lower.contains("bacterial_spot") || lower.contains("leaf_scorch")) {
            return "• Stop working in wet foliage to prevent spreading bacteria.\n• Remove fallen infected debris.\n• Apply copper-based bactericide (Copper oxychloride) per local extension guidance.\n• Use certified disease-free seed next cycle.";
        }
        if (lower.contains("powdery_mildew") || lower.contains("leaf_mold")) {
            return "• Improve canopy airflow and sunlight penetration.\n• Avoid excessive nitrogen fertilizer.\n• Spray wettable sulphur or potassium bicarbonate (organic) or recommended systemic fungicide.";
        }
        if (lower.contains("rust")) {
            return "• Remove alternate host weeds near field borders.\n• Ensure balanced potassium to strengthen leaf tissue.\n• Apply Propiconazole or Tebuconazole if severity exceeds 10% leaf area.";
        }
        if (lower.contains("spider_mites")) {
            return "• Wash undersides of leaves with gentle water jet to dislodge mites.\n• Apply Neem oil (2–3 ml/L) with mild soap emulsifier.\n• In heavy outbreaks, consult extension officer for a selective miticide.";
        }
        if (lower.contains("virus") || lower.contains("curl")) {
            return "• No chemical cure exists for viral infections.\n• Uproot & bag severely infected plants immediately.\n• Control whitefly/aphid vectors using yellow sticky traps and Neem oil sprays.\n• Plant virus-tolerant hybrids next season.";
        }
        if (lower.contains("scab") || lower.contains("black_rot") || lower.contains("esca") || lower.contains("haunglongbing")) {
            return "• Prune and destroy diseased wood/leaves safely away from field.\n• Disinfect pruning shears between plants.\n• For Citrus Greening (HLB), monitor Asian citrus psyllid vectors and confirm with KVK lab.";
        }
        return "• Isolate affected leaves and avoid wet-canopy handling.\n• Improve spacing & drainage to lower humidity.\n• Confirm diagnosis at your nearest Krishi Vigyan Kendra (KVK) before applying heavy sprays.";
    }

    public static List<String> getCropStages() {
        return Arrays.asList(GROWTH_STAGES);
    }
}
