package com.backpackmod.client;

/**
 * Built-in bilingual (Arabic & English) content for the interactive Pixel Guide.
 * Allows switching seamlessly between Arabic and English with a single button click
 * regardless of the player's Minecraft client language!
 */
public final class PixelGuideContent {
    public static final int CHAPTER_COUNT = 7;

    private static final String[] TITLES_EN = {
            "1. Pixel Workbench",
            "2. Backpacks & Tools",
            "3. Land & Padlock",
            "4. Clans, TPA & Duel",
            "5. Grave, Anchor, Orb",
            "6. Shop & Titles",
            "7. PvP, AFK & Admin"
    };

    private static final String[] TITLES_AR = {
            "1. طاولة التصنيع",
            "2. الشنط والأدوات",
            "3. الأرض والقفل",
            "4. الكلانات والنزال",
            "5. القبر والتشغيل",
            "6. المتجر والألقاب",
            "7. الحماية والأدمن"
    };

    private static final String[] BODIES_EN = {
            "All Pixel Mod tools, backpacks, utilities, and buildings are crafted EXCLUSIVELY in the Pixel Workbench!\n\n"
                    + "- Craft in a normal Crafting Table: Crafting Table in center + 4 Iron + 4 Gold.\n"
                    + "- Place it on the ground and Right-Click to open.\n"
                    + "- Automatically pulls materials from both your Inventory AND your equipped Pixel Backpack.\n"
                    + "- Upgrade Backpacks directly while keeping 100% of stored items!\n"
                    + "- Use x1 / x4 / x8 / MAX buttons for multi-crafting.",

            "- Press [B] anytime to open your equipped Pixel Backpack.\n"
                    + "- Upgrade Leather (27) up to Netherite (63 slots) using Netherite Scrap!\n"
                    + "- Install Magnet (1 Ender Eye) and Auto-Feed (1 Golden Carrot) upgrades in Pixel Workbench.\n"
                    + "- Hammers & Excavators mine 3x3 up to 7x7 areas and never break.\n"
                    + "- Press [V] to toggle Night Vision and [H] to cycle the Pixel HUD.",

            "- Pixel Land Claim protects your home chunks from griefers, explosions, and theft.\n"
                    + "- Toggle visible borders ON/OFF for FREE anytime in Claim Settings!\n"
                    + "- Clan members automatically share Land Claim trust.\n\n"
                    + "Personal Pixel Padlock:\n"
                    + "- Craft in Pixel Workbench (8 Iron + 2 Gold).\n"
                    + "- Right-Click a chest, barrel, furnace, or door with Padlock to lock it personally.\n"
                    + "- Shift + Right-Click your locked block (with ANY hand!) to open the Padlock Manager GUI: add/remove friends or Unlock & get your Padlock back!",

            "Press [P] anytime to open Pixel Hub:\n"
                    + "- Pixel Clans: Create a Clan with a colored Tag, invite friends, use Clan Chat, share Land Claims & Chunk Anchors, and disable Friendly-Fire.\n"
                    + "- Pixel TPA: Request to teleport safely to any online friend with one click.\n"
                    + "- Safe 1v1 Duel: Challenge any player with an OPTIONAL prize from the challenger only (ZERO gambling!). Both duelists are 100% isolated from outsiders and keep ALL items!",

            "- Pixel Gravestone: On death, ALL your items AND full XP are saved inside a protected Gravestone (only YOU can open it). Glowing trail lines guide you straight to your grave plus a tall beacon beam above it!\n"
                    + "- Pixel Chunk Anchor: Keeps 3x3 or 1x1 chunks loaded while you or any Clan member are online (max 2 per player). Right-Click changes mode; Shift+Right-Click toggles borders.\n"
                    + "- Pixel Villager Orb: Right-Click any Villager ONLY to capture it with all trades & level preserved, then Right-Click ground to release!",

            "- Craft Pixel Coins (4 Gold Ingots), Pixel Shop, and Pixel Trade easily in Pixel Workbench.\n"
                    + "- Pixel Waystone (8 Coins) & Return Stone (10 Coins) craft purely with Pixel Coins!\n"
                    + "- Buy server items or trade in Players' Market.\n"
                    + "- Custom Pixel Titles: Buy a Pixel Title Ticket (5 Coins) from Pixel Shop, Right-Click it (or open Titles tab via [P]), type ANY title and choose its color!",

            "- PvP Toggle (Settings Tab via [P]): OFF by default so nobody can hurt you. Turn ON to battle other PvP players (15s combat lock).\n"
                    + "- Smart AFK Shield: After 3 min idle, [AFK] protects you from mobs & players until you move!\n"
                    + "- Smart Mob Grief Control: Blocks Creeper block explosions & Enderman block stealing.\n"
                    + "- Creative Admin Panel: Press [O] in Creative mode to adjust all server settings, claim prices, and shop tools with zero slash commands!"
    };

    private static final String[] BODIES_AR = {
            "جميع أغراض مود بكسل (الأدوات، الشنط، الأدوات المساعدة، المباني) تُصنع حصرياً في طاولة تصنيع بكسل!\n\n"
                    + "- اصنعها في الكرافتنج العادي: طاولة كرافتنج بالوسط + 4 آيرون + 4 ذهب.\n"
                    + "- ضعها على الأرض واضغط عليها كليك يمين للفتح.\n"
                    + "- تسحب الموارد تلقائياً من الإنفنتوري وشنطة بكسل الملبوسة معاً.\n"
                    + "- تطوّر الشنط مباشرة مع حفظ كل الأغراض بداخلها!\n"
                    + "- تدعم التصنيع المتعدد بأزرار x1 و x4 و x8 و MAX.",

            "- اضغط [B] بأي وقت لفتح شنطة بكسل الملبوسة.\n"
                    + "- طوّر شنطتك من جلد (27 خانة) حتى نذرايت (63 خانة) باستخدام حطام النذرايت!\n"
                    + "- ركّب تطويرات المغناطيس (1 عين إندر) والأكل التلقائي (1 جزرة ذهبية) من طاولة التصنيع.\n"
                    + "- المطارق والجرافات تحفر من 3×3 حتى 7×7 ولا تنكسر أبداً.\n"
                    + "- اضغط [V] للرؤية الليلية و [H] لتبديل واجهة المعلومات.",

            "- جهاز حدود البيت يحمي أرضك من التخريب والانفجارات والسرقة.\n"
                    + "- يمكنك إظهار أو إخفاء حدود البيت مجاناً من إعدادات الجهاز بأي وقت!\n"
                    + "- أعضاء كلانك يحصلون تلقائياً على صلاحية البناء في أرضك.\n\n"
                    + "قفل الصناديق الشخصي (Pixel Padlock):\n"
                    + "- يُصنع في طاولة بكسل (8 آيرون + 2 ذهب).\n"
                    + "- كليك يمين بالقفل على أي صندوق أو برميل أو فرن أو باب لقفله لك وحدك.\n"
                    + "- اضغط Shift + كليك يمين على صندوقك المقفل (حتى بيد فاضية!) لفتح نافذة القفل: أضف/احذف أصدقاء أو فك القفل واسترجع مفتاحك!",

            "اضغط [P] بأي وقت لفتح قائمة بكسل:\n"
                    + "- الكلانات: أنشئ كلان باسم واختصار ولون، ادعُ أصدقاءك، تواصل بشات الكلان، وشارك حماية الأراضي وتشغيل المنطقة بدون ضرب صديق.\n"
                    + "- طلب التنقل (TPA): أرسل طلب تنقل لأي لاعب متصل بضغطة زر.\n"
                    + "- النزال الآمن 1 ضد 1: تحدَّ أي لاعب بجائزة اختيارية من طرف المتحدّي فقط (بدون أي رهان!). النزال معزول تماماً عن باقي اللاعبين وبدون خسارة أي أغراض!",

            "- قبر بكسل: إذا مت تنحفظ أغراضك + كل الإكس بي (XP) داخل قبر محمي باسمك فقط، وترسم لك اللعبة خطوط مضيئة تقودك مباشرة للقبر مع عمود نور عالي فوقه!\n"
                    + "- بلوك تشغيل المنطقة: يبقي 3×3 أو 1×1 تشنكات شغالة لمزارعك طالما أنت أو كلانك متصل (بحد أقصى بلوكتين). كليك يمين يبدّل الوضع و Shift+كليك يمين للحدود.\n"
                    + "- كرة نقل القرويين: كليك يمين على أي قروي فقط لحفظه بمهنته وتجارته كاملة، ثم كليك يمين على الأرض لإخراجه!",

            "- اصنع عملة بكسل (4 ذهب)، متجر بكسل، وورقة التبادل بسهولة في طاولة التصنيع.\n"
                    + "- بلوك التنقل (8 عملات) وحجر الرجوع (10 عملات) يُصنعون بعملات بكسل فقط!\n"
                    + "- اشترِ من متجر السيرفر أو اعرض أغراضك للبيع في سوق اللاعبين.\n"
                    + "- الألقاب المخصصة: اشترِ بطاقة لقب بكسل (5 عملات) من المتجر، واضغط عليها كليك يمين (أو تبويب الألقاب بزر [P]) واكتب أي لقب تبيه واختر لونه!",

            "- خيار الـ PvP (إعدادات بكسل بزر [P]): مطفى افتراضياً لحمايتك الكاملة، وعند تفعيله تقاتل المفعّلين مثلك فقط (مع قفل 15 ثانية أثناء القتال).\n"
                    + "- حماية الغياب الذكية (Smart AFK): بعد 3 دقائق بدون حركة يتفعّل [AFK] تلقائياً ويحميك من الوحوش واللاعبين!\n"
                    + "- منع تخريب الوحوش: يمنع الكريبر من تفجير البلوكات والإندرمان من سرقتها.\n"
                    + "- لوحة الأدمن (للكرييتف فقط): اضغط [O] في وضع الكرييتف لتعديل كل إعدادات السيرفر والمتجر بدون أي أوامر سلاش!"
    };

    public static String title(int chapter, boolean arabic) {
        int i = Math.max(0, Math.min(CHAPTER_COUNT - 1, chapter));
        return arabic ? TITLES_AR[i] : TITLES_EN[i];
    }

    public static String body(int chapter, boolean arabic) {
        int i = Math.max(0, Math.min(CHAPTER_COUNT - 1, chapter));
        return arabic ? BODIES_AR[i] : BODIES_EN[i];
    }

    private PixelGuideContent() {}
}
