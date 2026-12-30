[🇬🇧 English Version](README.md)

<div dir="rtl">

# سامانه گزارش‌گیر عامل هوش مصنوعی در جاوا (Agentic Database Reporter)

**نمونه‌ای کامل از اینکه کسب‌وکاری که از قبل بک‌اند دارد چطور یک گزارش‌گیر هوش مصنوعی به آن اضافه کند، و با استفاده از چیزهایی که همین حالا دارد هزینه و کار را کم نگه دارد.**

سیستم شما کار می‌کند. پایگاه داده دارد، use case دارد و شاید REST API هم دارد. حالا کاربرها می‌خواهند از آن بپرسند «دیروز چقدر فروختیم؟» یا «چرا فروش هفته‌ی گذشته کمتر بود؟» و با متن، جدول و نمودار جواب بگیرند. این پروژه یک راه کامل برای این کار در جاوا نشان می‌دهد، بدون اینکه گزارش‌هایتان را دوباره بنویسید.

هر سؤال این قدم‌ها را به ترتیب طی می‌کند و در اولین قدمی که کافی باشد جواب می‌گیرد:

۱. **جواب آماده.** سؤال‌های پرتکرار مستقیم به یک گزارش آماده می‌روند. مدل اصلاً صدا زده نمی‌شود، پس هزینه‌ی مدل هم ندارد.

۲. **همان use caseهایی که از قبل دارید.** برای سؤال‌های دیگر، مدل از بین use caseهای بک‌اند انتخاب می‌کند. ابزارهای مدل همین‌ها هستند.

۳. **پرس‌وجو از viewها.** فقط وقتی نه جواب آماده‌ای هست و نه use case مناسبی، مدل خودش یک پرس‌وجو می‌نویسد. این پرس‌وجو فقط به چند view فقط‌خواندنی می‌رسد، نه به جدول‌ها.

**این پروژه برای کسب‌وکار خاصی نیست.** اینجا با مثال یک کافه توضیحش می‌دهیم و داده‌ی نمونه‌اش برای چند فروشگاه کوچک است. فقط یک بسته (package) از کد می‌داند چه چیزی فروخته می‌شود و شما آن را با بسته‌ی خودتان عوض می‌کنید.

ساخته‌شده با Java 21، ‏Spring Boot 4، ‏Spring AI 2 و PostgreSQL 17.

> **این یک پروژه‌ی آموزشی است.** اینجا یک جواب کامل و دلیل هر تصمیم را می‌بینید. کسب‌وکار شما نیازهای خودش را دارد؛ پس از این پروژه برای پیدا کردن راه خودتان کمک بگیرید، نه به‌عنوان نسخه‌ی آماده. فرض‌های ما و راه‌های دیگر در بخش [راه مناسب خودتان را پیدا کنید](#own-approach) آمده است.

<img src="docs/images/demo-fa.gif" width="760" alt="فیلم کوتاه صفحه‌ی وب در پنج قدم: سه محصول پرفروش ماه گذشته با یک جمله و جدول، مراحل حساب‌شدن همان جواب، فروش روزانه با نمودار خطی، تعداد سفارش‌های لغوشده، و همان سؤال اول در یک فروشگاه دیگر با محصول‌های خودش">

*صفحه‌ی وب با فروشگاه‌های نمونه و تقویم شمسی، نیم دقیقه و بی‌صدا. نوار تیره‌ی پایین فقط برای این ویدیو اضافه شده است. همه‌ی این سؤال‌ها در قدم ۱ جواب گرفته‌اند: جواب آماده، بدون مدل و بدون کلید.*

| | |
|---|---|
| **استفاده از بک‌اند موجود** | REST API و دستیار هر دو همان use caseها را صدا می‌زنند. هر گزارش یک بار نوشته می‌شود و یک تعریف دارد |
| **اول جواب آماده** | سؤال‌های پرتکرار مدل لازم ندارند. سؤال تکراری هم جواب قبلی‌اش را می‌گیرد، اگر آن جواب از گزارش‌ها آمده باشد و داده تغییر نکرده باشد |
| **پرس‌وجو در آخر** | SQL آزاد آخرین قدم است، برای سؤال‌هایی که کسی پیش‌بینی نکرده. با یک تنظیم خاموش می‌شود |
| **امنیت در خودِ ساختار** | مدل هیچ‌وقت اتصال پایگاه داده، رمز یا شناسه‌ی مستأجر (tenant) را نمی‌گیرد. بین مدل و داده این‌ها قرار دارند: امنیت سطح سطر (Row-Level Security)، کارت دسترسی امضاشده برای هر پرس‌وجو، کاربر فقط‌خواندنی و تجزیه‌گر SQL |
| **عددهای کنترل‌شده** | هر مبلغی که در جواب می‌آید باید در نتیجه‌ی یک پرس‌وجو وجود داشته باشد، وگرنه آن جواب نمایش داده نمی‌شود |
| **مصرف محدود** | سقف زمان، توکن، تعداد فراخوانی ابزار و هزینه‌ی دلاری برای هر سؤال، هر کاربر و هر مستأجر |
| **مناسب دامنه‌های دیگر** | دامنه‌ی کسب‌وکار (اینجا فروشگاه) فقط یک بسته‌ی قابل تعویض است. یک تست مراقب است که هسته از دامنه بی‌خبر بماند |
| **اجرا بدون کلید** | گزارش‌ها، سؤال‌های پرتکرار، صفحه‌ی وب و همه‌ی تست‌ها بدون مدل کار می‌کنند |

## فهرست

- [هزینه و زمان کجا کم می‌شود؟](#savings)
- [معماری و جریان داده](#architecture)
- [راه مناسب خودتان را پیدا کنید](#own-approach)
- [شروع سریع](#quickstart)
- [پیکربندی](#configuration)
- [راهنمای توسعه و نگهداری](#development)
  - [گسترش اسکیما](#extend-schema)
  - [افزودن ابزار جدید به عامل](#custom-tools)
  - [استفاده برای دامنه‌ای دیگر](#other-domain)
  - [تست‌ها](#tests)
- [آمادگی برای محیط عملیاتی (Production)](#production)
- [API](#api)
- [وضعیت پروژه](#state)
- [مجوز](#license)

<a id="savings"></a>

## هزینه و زمان کجا کم می‌شود؟

مثال: یک کافه با دو شعبه. سیستم سفارش آن از قبل یک use case دارد که فروش را به تفکیک روز، شعبه یا کانال گزارش می‌دهد.

| صاحب کافه می‌پرسد | چه چیزی جواب می‌دهد | مدل چه می‌کند | شما چه می‌سازید |
|---|---|---|---|
| «دیروز چقدر فروختیم؟» | **۱. جواب آماده.** این سؤال در فهرست سؤال‌های پرتکرار است | هیچ کاری، چون صدا زده نمی‌شود | برای هر زبان یک سطر در جدول `quick_question`: شکل‌های مختلف سؤال، گزارش و یک جمله |
| «فروش شعبه‌ها را در هفته‌ی گذشته با هفته‌ی قبلش مقایسه کن» | **۲. use case فروش** | use case را انتخاب می‌کند، بازه و تفکیک را پر می‌کند و جواب را می‌نویسد | یک کلاس ابزار کوچک که همان use case را صدا می‌زند |
| «مردم معمولاً همراه قهوه چه چیزی می‌خرند؟» | **۳. پرس‌وجو از viewها.** جواب آماده‌ای نیست و هیچ use caseای هم این را نمی‌داند | یک `SELECT` می‌نویسد، اگر خطا داد اصلاحش می‌کند و جواب را می‌نویسد | viewها و توضیحشان، یک بار برای همه‌ی سؤال‌ها |

این قدم‌ها برای یک کلینیک، هتل یا انبار هم همین‌ها هستند. فقط use caseها و viewها فرق می‌کنند.

**چه چیزی این ترتیب را نگه می‌دارد؟** جاوا قبل از صدا زدن مدل دنبال جواب آماده می‌گردد. بعد از آن تصمیم با مدل است و [راهنمای مدل](src/main/resources/guide/guide.md) به آن می‌گوید اول از گزارش‌های آماده استفاده کند. برای سؤال‌های سخت، مثل «چرا»، می‌تواند چند گزارش و پرس‌وجو را ترکیب کند. می‌توانید ببینید هر عدد از کجا آمده است: ارقام use caseها برچسب *certified* (تأییدشده) دارند و ارقام پرس‌وجوهای خود مدل برچسب *computed* (محاسبه‌شده).

**سؤال‌ها می‌توانند به قدم‌های کم‌هزینه‌تر برسند.** اگر مدل مدام یک نوع پرس‌وجو بنویسد، `GET /api/v1/admin/gaps` آن را نشان می‌دهد. یعنی جای یک use case خالی است. آن را بسازید تا سؤال بعدی از همین نوع در قدم ۲ جواب بگیرد. اگر همه همان را می‌پرسند، برایش جواب آماده بگذارید.

**به‌جای use caseهای ما، use caseهای خودتان را بگذارید.** شش use case در [pack.shop.report](src/main/java/com/agenticreporter/pack/shop/report) نماینده‌ی همان‌هایی هستند که بک‌اند شما از قبل دارد. یک کلاس ابزار، use case را به مدل وصل می‌کند: کاربر را از ورود به سیستم می‌گیرد و به use case می‌دهد، و نتیجه را به شکل سطر و ستون برمی‌گرداند. یک نمونه‌ی کامل در بخش [افزودن ابزار جدید به عامل](#custom-tools) آمده است.

**مقدار صرفه‌جویی را اندازه نگرفته‌ایم.** جواب آماده قطعاً مدل را صدا نمی‌زند. ولی اینکه در مجموع چقدر صرفه‌جویی می‌کنید به این بستگی دارد که چند سؤال شما در قدم ۱ یا ۲ جواب بگیرد. جدول `run` هزینه و زمان هر سؤال را نگه می‌دارد، پس می‌توانید آن را برای کسب‌وکار خودتان اندازه بگیرید.

<a id="architecture"></a>

## معماری و جریان داده

</div>

```mermaid
flowchart TD
    q(["سؤال کاربر"]) --> pre{"سؤال آماده یا<br/>جواب ذخیره‌شده؟"}
    pre -->|بله| report["<b>قدم ۱: جواب آماده</b><br/>بدون نیاز به مدل"]
    pre -->|خیر| context["<b>زمینه‌ی اسکیما و ساخت پرامپت</b><br/>راهنما، تعریف‌ها، نام‌ها<br/>ستون‌ها، جدول تاریخ‌ها"]
    context --> model["<b>فراخوانی ابزار</b><br/>مدل قدم بعدی را انتخاب می‌کند"]
    model -->|فراخوانی ابزار| gate["دروازه‌ی ابزارها<br/>بودجه، بررسی ورودی، ثبت قدم‌ها"]
    gate -->|انتخاب اول| usecase["<b>قدم ۲<br/>use case</b><br/>که بک‌اند از قبل دارد"]
    gate -->|فقط اگر قدم ۲ کافی نباشد| guard["<b>قدم ۳: پرس‌وجو از<br/>view</b><br/>تجزیه‌گر با فهرست مجاز"]
    usecase --> db[("<b>اجرای پرس‌وجو</b><br/>کارت دسترسی امضاشده<br/>کاربر فقط‌خواندنی<br/>امنیت سطح سطر، ۵ ثانیه")]
    guard --> db
    db -->|بیست سطر اول و یادداشت‌ها| model
    guard -.->|خطایی که راه اصلاح را می‌گوید| model
    db -.->|خطای پرس‌وجو، پایان مهلت| model
    db --> store["انبار نتیجه‌ها<br/>همه‌ی سطرها"]
    model -->|متن| check["<b>ساخت پاسخ به زبان طبیعی</b><br/>کنترل عددها، کنترل زبان"]
    check -.->|یک فرصت دوم| model
    check --> answer(["پاسخ به کاربر<br/>متن، جدول، نمودار، اکسل"])
    store --> answer
    report --> answer
```

<div dir="rtl">

جواب آماده مستقیم از سؤال به پاسخ می‌رسد. برای بقیه‌ی سؤال‌ها، قدم‌های پررنگ همان خط لوله‌ی اصلی هستند: **سؤال کاربر ← زمینه‌ی اسکیما و ساخت پرامپت ← فراخوانی ابزار ← use case موجود، وگرنه پرس‌وجوی کنترل‌شده ← اجرای SQL ← ساخت پاسخ به زبان طبیعی ← پاسخ به کاربر**. بخش میانی یک حلقه است. مدل هر نتیجه را می‌بیند و قدم بعدی را انتخاب می‌کند، تا وقتی که بتواند جواب بدهد.

### تصمیم‌های کلیدی

**اول از چیزی که هست استفاده کن، پرس‌وجو در آخر.** گزارش‌ها use caseهای معمولی هستند و از هوش مصنوعی خبر ندارند. REST API و ابزارهای مدل همان کلاس‌های جاوا را صدا می‌زنند، پس صفحه‌های دیگر سیستم و دستیار نمی‌توانند دو تعریف متفاوت از «فروش» داشته باشند. SQL آزاد فقط برای سؤال‌هایی است که هیچ use caseای پوشش نمی‌دهد.

**مدل تصمیم می‌گیرد، کد محافظت می‌کند.** مدل فقط می‌تواند متن بنویسد. جاوا این متن را می‌خواند و تصمیم می‌گیرد چه چیزی اجرا شود. پس هر چیزی که کد درباره‌اش تصمیم می‌گیرد قابل تضمین است و هیچ بخشی از امنیت به حرف‌شنوی مدل از پرامپت وابسته نیست.

**زمینه‌ی اسکیما: view به‌جای جدول.** مدل پنج view با نام‌های گویا می‌بیند، نه جدول‌های پشت آن‌ها را. joinها، تقویم و حساب سفارش‌های لغوشده از قبل داخل viewها حل شده‌اند. پرامپت ستون‌ها و تعریف‌ها را دارد، ولی نام محصول‌ها را ندارد و مدل آن‌ها را با ابزار جست‌وجو پیدا می‌کند. به همین دلیل پرامپت با بزرگ‌شدن داده بزرگ نمی‌شود. نتیجه‌ها هم کوتاه می‌شوند: مدل فقط ۲۰ سطر اول را می‌گیرد و نتیجه‌ی کامل برای جدول و Excel روی سرور می‌ماند.

**جلوگیری از SQL Injection: پنج لایه‌ی مستقل.**

| لایه | کار آن | محل |
|---|---|---|
| ۱. تجزیه‌گر | فقط یک `SELECT` روی viewها و تابع‌های مجاز را می‌پذیرد و آن را از روی ساختار تجزیه‌شده دوباره می‌نویسد | [SqlGuard](src/main/java/com/agenticreporter/sql/SqlGuard.java) |
| ۲. ورودی پایگاه داده | متن SQL فقط *پارامترِ* یک تابع پایگاه داده است و آن تابع دقیقاً یک `SELECT` را می‌پذیرد | [V3__views.sql](src/main/resources/db/migration/V3__views.sql) |
| ۳. سطح دسترسی | کاربر پایگاه داده فقط viewها را می‌خواند، آن هم در تراکنش فقط‌خواندنی | [00_roles.sql](database/init/00_roles.sql) |
| ۴. امنیت سطح سطر | بدون کارت امضاشده‌ای که ۶۰ ثانیه اعتبار دارد، همه‌ی viewها خالی هستند | [V2__lock.sql](src/main/resources/db/migration/V2__lock.sql) |
| ۵. سقف‌ها | زمان، سطر، حجم، فایل موقت و حافظه | [application.yml](src/main/resources/application.yml)، [compose.yaml](compose.yaml) |

**خطای SQL به حلقه برمی‌گردد.** هیچ ابزاری برای مدل exception پرتاب نمی‌کند. ابزار خطایی برمی‌گرداند که راه اصلاح را نشان می‌دهد، مثل `column "colour" does not exist` یا `There is no product named Wireles mouse. Close: Wireless mouse`. مدل در قدم بعدی خودش را اصلاح می‌کند. شمارنده‌ی جداگانه‌ای برای تلاش مجدد وجود ندارد، چون هر تلاش تازه از همان بودجه مصرف می‌کند.

**عدد غلط بدتر از جواب خشک است.** اگر عددی در متن باشد که در هیچ نتیجه‌ای نیست، مدل یک فرصت دیگر می‌گیرد. اگر باز هم درست نشد، کاربر فقط جدول‌ها را بدون متن می‌بیند.

همه‌ی بخش‌ها و دلیل هر تصمیم در [docs/ARCHITECTURE.md](docs/ARCHITECTURE.md) (به انگلیسی) آمده است.

<a id="own-approach"></a>

## راه مناسب خودتان را پیدا کنید

فرض ما این بود که کسب‌وکار از قبل وجود دارد: سیستمش کار می‌کند، داده‌اش در PostgreSQL است و مشتری‌های زیادی از همان پایگاه داده‌ی مشترک استفاده می‌کنند. سؤال این بود که چطور هوش مصنوعی را با بهترین کیفیت و کمترین هدررفت به آن اضافه کنیم. این مخزن جوابی است که **با همین فرض‌ها** به آن رسیدیم. برای کسب‌وکار شما ممکن است راه بهتری وجود داشته باشد.

هر قدم در نمودار بالا یک انتزاع (abstraction) است: کاری که باید انجام شود، و یک روش برای انجام آن. خودِ کار معمولاً می‌ماند، ولی روش آن می‌تواند عوض شود.

### سؤال‌هایی که اول از خودتان بپرسید

| سؤال | فرض ما | اگر برای شما فرق دارد |
|---|---|---|
| سیستم شما از قبل چه use caseهایی دارد؟ | چند گزارش با فیلترهای خوب، که REST API هم از آن‌ها استفاده می‌کند | اگر هیچ‌کدام را ندارید، با viewها شروع کنید و برای هر نوع سؤالی که مدام تکرار می‌شود یک use case بسازید |
| کاربرها واقعاً چه می‌پرسند؟ | چند سؤال پرتکرار و تعداد زیادی سؤال پیش‌بینی‌نشده | اگر بیست سؤال تقریباً همه‌چیز را پوشش می‌دهد، شاید چند دکمه با گزارش آماده کافی باشد و اصلاً مدل لازم نداشته باشید |
| سیستم اصلی چقدر بار اضافه را تحمل می‌کند؟ | پرس‌وجوهای کوچک و محدود مشکلی ندارند | دستیار را به یک کپی از داده وصل کنید. مثال پایین همین را نشان می‌دهد |
| چه کس دیگری همین ارقام را لازم دارد؟ | فقط همین دستیار و REST API آن | اگر داشبورد و Excel هم به آن‌ها نیاز دارند، «فروش» را یک بار در یک لایه‌ی معنایی (semantic layer) تعریف کنید تا ابزارها از همان لایه بپرسند |
| مشتری‌ها چقدر باید از هم جدا باشند؟ | جدول‌ها مشترک‌اند و امنیت سطح سطر آن‌ها را جدا می‌کند | یک پایگاه داده برای هر مشتری جدایی قوی‌تری می‌دهد، ولی نگهداری آن کار بیشتری دارد |
| داده اجازه دارد از سرورهای شما خارج شود؟ | سرویس‌دهنده‌ی مدل می‌تواند نام محصول‌ها، شعبه‌ها و کارکنان و حداکثر ۲۰ سطر از هر نتیجه را ببیند | یک مدل باز را روی سرور خودتان اجرا کنید، و اول آزمایش کنید که از ابزارها به‌اندازه‌ی کافی خوب استفاده می‌کند |
| کاربرها کجا می‌خواهند بپرسند؟ | در یک صفحه‌ی جدا | REST API را در برنامه‌ای که همین حالا دارند به کار ببرید، یا ابزارها را با MCP در اختیار دستیاری بگذارید که از قبل استفاده می‌کنند |
| عدد غلط چقدر گران تمام می‌شود؟ | زیاد؛ برای همین به‌جای عدد غلط، متن را نشان نمی‌دهیم | اگر ارقام وارد اظهارنامه‌ی مالیاتی می‌شوند، SQL آزاد را با `reporter.sql.enabled` خاموش کنید |

<a id="separate-database"></a>

### مثال: برداشتن بار از روی سیستم اصلی

در حالت پیش‌فرض، دستیار از همان PostgreSQL می‌خواند که فروشگاه با آن کار می‌کند. سقف زمان، سطر و سؤال‌های هم‌زمان این بار را کم نگه می‌دارد، ولی آن را از بین نمی‌برد. اگر همین مقدار هم برای سیستم شما زیاد است، این دو را از هم جدا کنید:

| دستیار از کجا می‌خواند | داده چقدر تازه است | چه چیزی در این پروژه عوض می‌شود |
|---|---|---|
| پایگاه داده‌ی اصلی (مثل اینجا) | همیشه به‌روز | هیچ چیز |
| یک read replica از آن | معمولاً چند ثانیه عقب‌تر | `REPORTS_DB_URL` را تنظیم کنید. viewها، کاربرها و امنیت سطح سطر همراه replica می‌آیند |
| یک PostgreSQL دوم فقط برای گزارش‌ها، که با logical replication یا یک کار زمان‌بندی‌شده پر می‌شود | از چند ثانیه تا یک روز عقب‌تر، بسته به روش پر کردن | `REPORTS_DB_URL` را تنظیم کنید و viewها، کاربرها و امنیت سطح سطر را آنجا هم بسازید. `card.secret` را هم کپی کنید، چون کارت دسترسی را پایگاه داده‌ی اصلی امضا می‌کند و دومی آن را بررسی می‌کند. در عوض می‌توانید داده را به شکلی نگه دارید که برای گزارش مناسب است، مثلاً جمع هر روز |
| انبار داده (data warehouse) یا lakehouse | اغلب از چند دقیقه تا یک روز عقب‌تر | کار بیشتری دارد. [LockedDatabase](src/main/java/com/agenticreporter/data/LockedDatabase.java) و قفل داده از امکانات PostgreSQL استفاده می‌کنند، پس باید فیلتر سطرِ سیستم جدید را جایگزین کنید. SQL گزارش‌ها و فهرست تابع‌های مجاز نگهبان هم باید با گویش SQL آن سازگار شوند. حلقه، بودجه، کنترل عددها، نتیجه‌های ذخیره‌شده و صفحه‌ی وب می‌مانند |

ما فقط ردیف اول را آزمایش کرده‌ایم.

**مراقب داده‌ی قدیمی باشید.** اگر کپی هر شب پر شود، جواب «امروز چقدر فروختیم؟» عددی است که خیلی کمتر از واقعیت است. کنترل عددها متوجه نمی‌شود، چون آن عدد واقعاً در یک نتیجه وجود دارد. پس مدل و کاربر باید بدانند داده تا چه زمانی کامل است. جای این کار متد `dataUntil` در [DataTime](src/main/java/com/agenticreporter/reports/DataTime.java) است. اینجا همیشه زمان فعلی را برمی‌گرداند، چون فقط یک پایگاه داده داریم. اگر از کپی می‌خوانید، زمان آخرین به‌روزرسانی را برگردانید و روز را هم نشان دهید، چون متن‌هایی که از آن استفاده می‌کنند فقط ساعت را نشان می‌دهند.

با ساده‌ترین راهی شروع کنید که نیازتان را برآورده می‌کند، و وقتی آن را عوض کنید که اندازه‌گیری‌ها لزومش را نشان دهند.

### چیزهایی که در هر راهی نگه می‌داریم

- مدل تصمیم می‌گیرد، کد محافظت می‌کند.
- کاربر و مستأجر از ورود به سیستم مشخص می‌شوند، نه از متن مدل.
- هر عددی که در جواب می‌آید از یک نتیجه آمده است، نه از حافظه‌ی مدل.
- هر سؤال سقف مصرف دارد و هر قدم ثبت می‌شود.

اینکه کدام راه برای شما بهتر است، با سؤال‌های واقعی که جوابشان را می‌دانید معلوم می‌شود. جمع کردن آن‌ها را زود شروع کنید. این مخزن هنوز چنین مجموعه‌ای ندارد.

راه بهتری برای کار خودتان پیدا کرده‌اید؟ [یک issue باز کنید](https://github.com/sepehreghdami/agentic-reporter/issues) و برای ما هم بنویسید.

<a id="quickstart"></a>

## شروع سریع

### پیش‌نیازها

| | |
|---|---|
| JDK 21 | با `java -version` بررسی کنید |
| Docker همراه Compose | برای PostgreSQL 17 و همچنین برای تست‌های یکپارچگی |
| Maven | نصب لازم نیست، wrapper آن (`mvnw`) داخل پروژه است |
| کلید یک مدل (اختیاری) | [Anthropic](https://platform.claude.com/) یا [OpenRouter](https://openrouter.ai/) |

در ویندوز به‌جای `./mvnw` بنویسید `.\mvnw`.

### اجرا

**۱.** فایل تنظیمات را کپی کنید و دو رمز داخل فایل جدید را عوض کنید. Git فایل `.env` را نادیده می‌گیرد.

</div>

```bash
cp .env.example .env
```

<div dir="rtl">

**۲.** پایگاه داده را بالا بیاورید. فقط روی همین کامپیوتر و روی پورت 5433 در دسترس است.

</div>

```bash
docker compose up -d
```

<div dir="rtl">

**۳.** برنامه را اجرا کنید. اجرای اول جدول‌ها را می‌سازد و یک سال داده‌ی نمونه در آن‌ها می‌ریزد.

</div>

```bash
./mvnw spring-boot:run "-Dspring-boot.run.profiles=dev"
```

<div dir="rtl">

**۴.** آدرس <http://localhost:8080> را باز کنید و کاربر `gadget-shop-owner` را انتخاب کنید. برای دیدن صفحه به فارسی و با تقویم شمسی، کاربر `bookshop-one-owner` را انتخاب کنید.

### امتحان کنید

این سؤال‌ها **بدون کلید** کار می‌کنند، چون یک گزارش آماده جوابشان را می‌دهد:

- «سه محصول پرفروش ماه گذشته کدام بودند؟» (*What were the top 3 selling products last month?*)
- «دیروز چقدر فروختیم؟»
- «هفته گذشته چقدر فروختیم؟»

این سؤال‌ها به مدل نیاز دارند:

- «چرا فروش هفته‌ی گذشته کمتر بود؟»
- «کدام محصول‌ها معمولاً همراه Action camera خریده می‌شوند؟»
- «فروش ساعتی آذرماه را برای وب‌سایت و اپلیکیشن مقایسه کن.»
- «از آبان به بعد کدام کارمند بیشترین سفارش لغوشده را دارد؟»
- «چند هدفون در انبار مانده؟» (این داده در سیستم نیست. دستیار همین را می‌گوید و یک تیکت ثبت می‌کند.)

برای این دسته، یک کلید در `.env` بگذارید و برنامه را دوباره اجرا کنید:

| ارائه‌دهنده | متغیر در `.env` | پروفایل در قدم ۳ | مدل |
|---|---|---|---|
| Anthropic | `ANTHROPIC_API_KEY` | `dev` | Claude Sonnet 5.6 |
| OpenRouter | `OPENROUTER_API_KEY` | `dev,openrouter` | GPT-6 Luna، بسیار ارزان‌تر |

در محیط توسعه، ساعت برنامه روی ۲۲ دسامبر ۲۰۲۶ (۱ دی ۱۴۰۵) ثابت است تا «دیروز» همیشه یک روز مشخص باشد.

### فروشگاه‌های نمونه

| نام ورود | فروشگاه | چه چیزی را می‌آزماید |
|---|---|---|
| `gadget-shop-owner` | Gadget Shop | دو شعبه، یورو، و [رویدادهای کاشته‌شده](docs/ARCHITECTURE.md#sample-data) که جواب خوبِ یک سؤال «چرا» باید پیدایشان کند |
| `gadget-shop-central` | همان فروشگاه | مدیری که فقط یک شعبه را می‌بیند و هزینه‌ها را نمی‌بیند |
| `bookshop-one-owner` | کتاب‌فروشی یک | زبان فارسی و تقویم شمسی |
| `night-shop-owner` | فروشگاه شب | تا ساعت دو بامداد باز است، پس روز کاری بعد از نیمه‌شب تمام می‌شود |
| `green-basket-owner` | سبد سبز | بیشتر سفارش‌ها از اپلیکیشن می‌آید |
| `twin-outlets-owner` | Twin Outlets | دلار، ساعت نیویورک، و هفته‌ای که از یکشنبه شروع می‌شود |
| `staff` | همکاران خودمان | فقط `/api/v1/admin/**`، بدون داده‌ی کسب‌وکارها |

### اگر چیزی کار نکرد

- **پورت 5433 یا 8080 اشغال است.** مقدار `POSTGRES_PORT` را در `.env` عوض کنید، یا برنامه را با `"-Dspring-boot.run.arguments=--server.port=8081"` اجرا کنید.
- **خطای password authentication failed.** رمزها فقط هنگام ساخته‌شدن volume پایگاه داده تنظیم می‌شوند. اگر `.env` را بعداً عوض کرده‌اید، volume باید دوباره ساخته شود: `docker compose down -v`. این دستور پایگاه داده‌ی توسعه را پاک می‌کند.
- **پشت پروکسی هستید.** جاوا متغیر `HTTPS_PROXY` را نمی‌خواند. این را اضافه کنید: `"-Dspring-boot.run.jvmArguments=-Dhttps.proxyHost=... -Dhttps.proxyPort=..."`.
- **IntelliJ.** کلاس `AgenticReporterApplication` را با پروفایل فعال `dev` اجرا کنید و پوشه‌ی پروژه را working directory بگذارید تا `.env` پیدا شود.

<a id="configuration"></a>

## پیکربندی

رمزها و کلیدها فقط از متغیرهای محیطی می‌آیند. پروفایل `dev` فایل `.env` را هم می‌خواند.

| متغیر | کجا استفاده می‌شود | معنی |
|---|---|---|
| `POSTGRES_PASSWORD` | compose | رمز مدیر پایگاه داده‌ی توسعه |
| `REPORTER_DB_PASSWORD` | compose، ‏`dev` | یک رمز مشترک برای همه‌ی کاربرهای پایگاه داده در محیط توسعه |
| `POSTGRES_PORT` | compose، ‏`dev` | پورت روی این کامپیوتر، پیش‌فرض 5433 |
| `ANTHROPIC_API_KEY` | همه | کلید مدل پیش‌فرض |
| `OPENROUTER_API_KEY` | `openrouter` | کلید مدل ارزان‌تر |
| `DEV_LOGIN_KEY` | `dev` | کلید امضای ورود توسعه. اگر خالی باشد، در هر اجرا یک کلید تازه ساخته می‌شود |
| `DB_URL`، ‏`REPORTS_DB_URL` | عملیاتی | آدرس پایگاه داده، و در صورت نیاز آدرس [پایگاه داده‌ی جدا برای گزارش‌ها](#separate-database) |
| `DB_OWNER_PASSWORD`، ‏`DB_APP_PASSWORD`، ‏`DB_AI_PASSWORD`، ‏`DB_AI_BASIC_PASSWORD` | عملیاتی | برای هر کاربر پایگاه داده یک رمز جدا |
| `SPRING_SECURITY_OAUTH2_RESOURCESERVER_JWT_ISSUER_URI` | عملیاتی | چه کسی توکن‌های ورود را امضا می‌کند |

همه‌ی سقف‌ها، مدل و قیمت آن در [application.yml](src/main/resources/application.yml) با توضیح آمده‌اند. مهم‌ترین کلید `reporter.sql.enabled` است: وقتی SQL آزاد خاموش باشد، مدل فقط از گزارش‌های آماده و پرس‌وجوهای ساده‌ای استفاده می‌کند که جاوا می‌سازد.

<a id="development"></a>

## راهنمای توسعه و نگهداری

| بسته (package) | محتوا |
|---|---|
| `agent` | حلقه، ابزارها، راهنمای مدل و بودجه. خواندن کد را از [ReportAgent](src/main/java/com/agenticreporter/agent/ReportAgent.java) شروع کنید |
| `sql`، ‏`data` | نگهبان SQL، و تنها راه رسیدن به داده‌ی کسب‌وکار |
| `answer`، ‏`results` | کنترل متن جواب، ذخیره و خروجی‌گرفتن از نتیجه‌های کامل |
| `questions`، ‏`conversation` | اجرا در پس‌زمینه، نمایش پیشرفت، جواب‌های ذخیره‌شده، تاریخچه |
| `reports` | قطعه‌های سازنده‌ی گزارش‌های آماده |
| `identity`، ‏`limits`، ‏`gaps`، ‏`admin`، ‏`calendar` | چه کسی می‌پرسد، چقدر اجازه دارد، چه چیزی کم است، بازبینی، تقویم‌ها |
| `pack.shop` | **هر چیزی که به فروشگاه مربوط است:** گزارش‌ها، viewها، تعریف‌ها، داده‌ی نمونه |

<a id="extend-schema"></a>

### گسترش اسکیما

مدل فقط چیزی را می‌بیند که شما برایش می‌نویسید. مثال: نظر مشتری‌ها درباره‌ی محصول‌ها.

**۱. جدول، محافظت و view** در یک migration تازه به نام `V7__reviews.sql`. دو خط `ROW LEVEL SECURITY` همان چیزی است که مستأجرها را از هم جدا می‌کند. هیچ‌وقت آن‌ها را جا نیندازید.

</div>

```sql
CREATE TABLE product_review (
    id         bigint   GENERATED BY DEFAULT AS IDENTITY,
    tenant_id  bigint   NOT NULL,
    branch_id  bigint   NOT NULL,
    product_id bigint   NOT NULL,
    written_on date     NOT NULL,
    stars      smallint NOT NULL CHECK (stars BETWEEN 1 AND 5),
    PRIMARY KEY (tenant_id, id),
    FOREIGN KEY (tenant_id, branch_id)  REFERENCES branch (tenant_id, id),
    FOREIGN KEY (tenant_id, product_id) REFERENCES product (tenant_id, id)
);
CREATE INDEX product_review_by_day ON product_review (tenant_id, written_on);

ALTER TABLE product_review ENABLE ROW LEVEL SECURITY;
ALTER TABLE product_review FORCE ROW LEVEL SECURITY;
CREATE POLICY own_business ON product_review USING (tenant_id = (SELECT current_tenant()));
CREATE POLICY shop_all ON product_review TO shop_app USING (true);
GRANT SELECT, INSERT, UPDATE, DELETE ON product_review TO shop_app;

CREATE VIEW ai.reviews WITH (security_barrier = true) AS
SELECT r.id AS review_id, b.name AS branch, p.name AS product, r.written_on, r.stars
FROM product_review r
JOIN branch b  ON b.tenant_id = r.tenant_id AND b.id = r.branch_id        -- a manager sees only their own branches
JOIN product p ON p.tenant_id = r.tenant_id AND p.id = r.product_id
WHERE r.written_on >= (SELECT first_visible_day());
GRANT SELECT ON ai.reviews TO reporter_ai, reporter_ai_basic;
```

<div dir="rtl">

**۲. نگهبان.** این view را به [ShopViews](src/main/java/com/agenticreporter/pack/shop/assistant/ShopViews.java) و ستون `written_on` را به ستون‌های تاریخ همان‌جا اضافه کنید. تا آن زمان نگهبان این view را رد می‌کند.

</div>

```java
"reviews", List.of("review_id", "branch", "product", "written_on", "stars"),
```

<div dir="rtl">

**۳. راهنمای مدل.** در [data_guide.md](src/main/resources/shop/data_guide.md) با یکی دو خط توضیح دهید که هر سطر چیست و چه چیزی ممکن است اشتباه فهمیده شود. «نظر مشتری‌ها» را هم از فهرست داده‌های ناموجود در همان فایل و از `ShopPack.missingDataTopics()` بردارید.

</div>

```
reviews: one row per review of a product.
  review_id, branch, product, written_on, stars (1 to 5, 5 is best)
```

<div dir="rtl">

**۴. عنوان ستون‌ها** برای جدول و Excel: در `columns.properties` بنویسید `column.stars=Stars` و در `columns_fa.properties` بنویسید `column.stars=ستاره`.

**۵. کنترل.** تست `ShopViewsIT` رد می‌شود اگر ستون‌ها در پایگاه داده، نگهبان و راهنما یکی نباشند. بعد سؤال‌های واقعی بپرسید و قدم‌های مدل را بخوانید (`GET /api/v1/runs/{id}/steps`).

چند توصیه:

- **تا جای ممکن کم به مدل بدهید.** داده‌ی شخصی، شناسه‌های فنی و ستون‌هایی که کسی درباره‌شان نمی‌پرسد را کنار بگذارید.
- **دام‌ها را در view حل کنید، نه در پرامپت.** مثال: مبلغ سفارش لغوشده `NULL` است، پس جمع حتی بدون فیلتر هم درست درمی‌آید.
- **سؤالی که مدام تکرار می‌شود، گزارش آماده لازم دارد.** `GET /api/v1/admin/gaps` این سؤال‌ها را می‌شمارد.

<a id="custom-tools"></a>

### افزودن ابزار جدید به عامل

هر ابزار یک Spring bean است که `AgentTools` را پیاده‌سازی می‌کند. ورودی آن یک record است و `ToolFactory` دروازه را جلوی آن می‌گذارد. پس بودجه، ثبت قدم‌ها، نمایش پیشرفت، ذخیره‌ی نتیجه و پیام خطا از قبل آماده‌اند.

مثال: گزارش مشتری‌های جدید. **اول use case** در `pack.shop.report`، که از هوش مصنوعی هیچ خبری ندارد:

</div>

```java
package com.agenticreporter.pack.shop.report;

import com.agenticreporter.data.SqlQuery;
import com.agenticreporter.identity.AccessScope;
import com.agenticreporter.reports.Column;
import com.agenticreporter.reports.ColumnKind;
import com.agenticreporter.reports.Period;
import com.agenticreporter.reports.QueryResult;
import com.agenticreporter.reports.QueryRunner;
import org.springframework.stereotype.Service;

import java.util.List;

/** New customers per branch and city. */
@Service
public class GetNewCustomersUseCase {

    private static final List<Column> COLUMNS = List.of(
            new Column("branch", ColumnKind.TEXT), new Column("city", ColumnKind.TEXT), new Column("new_customers", ColumnKind.NUMBER));

    private final QueryRunner queries;

    GetNewCustomersUseCase(QueryRunner queries) {
        this.queries = queries;
    }

    public QueryResult execute(Period period, AccessScope scope) {
        period.atMost(Fields.MAX_DAYS);
        return queries.run(scope, new SqlQuery("""
                SELECT branch, city, count(*) FROM customers
                WHERE registered_on BETWEEN ? AND ?
                GROUP BY branch, city ORDER BY 3 DESC, 1, 2""", List.of(period.from(), period.to())), COLUMNS);
    }
}
```

<div dir="rtl">

**بعد خود ابزار** در `pack.shop.assistant`:

</div>

```java
package com.agenticreporter.pack.shop.assistant;

import com.agenticreporter.agent.AgentTools;
import com.agenticreporter.agent.ToolFactory;
import com.agenticreporter.agent.ToolOutput;
import com.agenticreporter.pack.shop.report.GetNewCustomersUseCase;
import com.agenticreporter.reports.Period;
import org.springframework.ai.tool.ToolCallback;
import org.springframework.ai.tool.annotation.ToolParam;
import org.springframework.stereotype.Component;

import java.util.List;

@Component
class NewCustomersTool implements AgentTools {

    record NewCustomers(
            @ToolParam(description = "One short sentence for the owner, in the owner's language, about what this step looks at") String purpose,
            @ToolParam(description = "First day, such as 2026-12-01") String from,
            @ToolParam(description = "Last day, included") String to) implements PeriodInput {
    }

    private final List<ToolCallback> tools;

    NewCustomersTool(ToolFactory factory, GetNewCustomersUseCase getNewCustomers) {
        this.tools = List.of(factory.dataTool("get_new_customers", "Certified. New customers per branch and city.", NewCustomers.class,
                (input, run) -> {
                    Period period = new Period(PeriodInput.day("from", input.from()), PeriodInput.day("to", input.to()));
                    return new ToolOutput.Figures(getNewCustomers.execute(period, run.scope()), null, List.of());
                }));
    }

    @Override
    public List<ToolCallback> tools() {
        return tools;
    }
}
```

<div dir="rtl">

**در آخر** نام `get_new_customers` را به `REPORTS` در [ShopPack](src/main/java/com/agenticreporter/pack/shop/assistant/ShopPack.java) و عنوان `column.new_customers` را به هر دو فایل `columns*.properties` اضافه کنید.

فهرست خالیِ آخر یعنی «این جواب را دوباره استفاده نکن». اثر انگشت جواب‌های ذخیره‌شده تغییر سفارش‌ها، تراکنش‌ها و نام‌ها را می‌بیند، ولی تغییر مشتری‌ها را نه. اگر می‌خواهید جواب دوباره استفاده شود، جدول را به view ‏`ai.changes` اضافه کنید و مثل `ProfitReportTool` مقدار `input.usedPeriods(dataState, run.scope())` را برگردانید.

**قاعده‌های یک ابزار**

1. **کاربر از `run.scope()` می‌آید،** نه از پارامتر. مدل نباید بتواند نام یک مستأجر یا نقش را بگوید.
2. **ابزاری که کاربر اجازه‌اش را ندارد، برای او اصلاً وجود ندارد.** متد `areFor` را بازنویسی کنید.
3. **با `ReportException` بگویید چه چیزی غلط بود و چه باید کرد.** مدل این پیام را می‌خواند.
4. **چند ابزار کلی بهتر از تعداد زیادی ابزار ریز است.** هر ابزار اضافه انتخاب را سخت‌تر می‌کند.
5. **ابزاری که می‌خواند، هیچ‌وقت نمی‌نویسد.** هر کاری که بیرون از سیستم اثر دارد به تأیید یک انسان نیاز دارد.

**خروجی فایل، ایمیل و هشدار**

| قابلیت | جای درست آن |
|---|---|
| خروجی CSV یا PDF از یک نتیجه | ابزار لازم ندارد. همه‌ی سطرها از قبل ذخیره شده‌اند، پس کنار دانلود Excel در [RunController](src/main/java/com/agenticreporter/questions/RunController.java) یک دانلود دیگر اضافه کنید. سطرها از داخل مدل رد نمی‌شوند |
| ارسال ایمیل | ابزار فقط *آماده* می‌کند: یک پیش‌نویس ذخیره می‌کند و برمی‌گرداند «The owner has to confirm it». ارسال را endpoint خودتان بعد از کلیک کاربر انجام می‌دهد. گیرنده را از دفترچه‌ی آدرس خودتان بردارید، نه از متن مدل، چون ممکن است متنی داخل داده‌ها یک دستور پنهان باشد |
| هشدار («اگر فروش ۲۰٪ کم شد خبرم کن») | ابزار یک قاعده ذخیره می‌کند، باز هم بعد از کلیک کاربر. یک کار زمان‌بندی‌شده گزارش آماده را صدا می‌زند و مقایسه می‌کند. شب‌ها به مدل نیازی نیست |

<a id="other-domain"></a>

### استفاده برای دامنه‌ای دیگر

بسته‌ی `pack.shop` را کپی کنید و جدول‌ها و viewهای کسب‌وکار را در migrationها عوض کنید. هر بسته از این‌ها ساخته می‌شود: یک `BusinessPack` (نقش، تعریف‌ها، عنوان‌ها، موضوع داده‌های ناموجود)، یک `ViewCatalog` (viewها و ستون‌ها برای نگهبان) و گزارش‌ها به شکل `AgentTools`. حلقه، نگهبان، قفل داده، سقف‌ها و صفحه‌ی وب تغییر نمی‌کنند. اگر هسته به دامنه وابسته شود، `ArchitectureTest` رد می‌شود.

<a id="tests"></a>

### تست‌ها

</div>

```bash
./mvnw test        # fast tests, without Docker
./mvnw verify      # all tests, with a real PostgreSQL in a container
```

<div dir="rtl">

در تست‌ها یک مدل ساختگی که از روی سناریو جواب می‌دهد جای مدل واقعی را می‌گیرد، پس نه کلید لازم است و نه هزینه‌ای دارد. تست‌ها به قفل داده و نگهبان حمله می‌کنند، در جواب‌ها عدد غلط می‌نویسند، ارتباط با مدل را قطع می‌کنند و هر گزارش را با یک پرس‌وجوی مستقل مقایسه می‌کنند.

GitHub همه‌ی این تست‌ها را برای هر Pull Request اجرا می‌کند ([tests.yml](.github/workflows/tests.yml)).

<a id="production"></a>

## آمادگی برای محیط عملیاتی (Production)

### ایمنی پایگاه داده

- [ ] **کاربر جداگانه‌ی فقط‌خواندنی.** کاربر `reporter_ai` فقط viewهای اسکیمای `ai` را می‌خواند. برای هر کاربر پایگاه داده یک رمز جدا بگذارید. از `01_passwords.sh` استفاده نکنید، چون فقط برای توسعه است.
- [ ] **مهلت اجرا:** ۵ ثانیه برای هر پرس‌وجو، هم در پایگاه داده (`statement_timeout`) و هم در driver.
- [ ] **سقف سطر:** ۵۰٬۰۰۰ سطر و ۲۰ مگابایت برای هر نتیجه.
- [ ] **سقف حافظه** برای هر process در PostgreSQL، مثل `compose.yaml`. خود PostgreSQL چنین تنظیمی ندارد. اگر سرویس‌دهنده‌ی شما آن را ارائه نمی‌کند، گزارش‌ها را از یک replica بخوانید (`REPORTS_DB_URL`).
- [ ] **به‌روزرسانی‌های PostgreSQL را زود نصب کنید.** جدایی مستأجرها به آن وابسته است.
- [ ] **بعد از هر تغییر اسکیما `AccessLockIT` را اجرا کنید.**
- [ ] **پروفایل `dev` را هرگز فعال نکنید.** این پروفایل ورود بدون رمز دارد.

### توهم مدل (Hallucination) و ناهماهنگی اسکیما (Schema Drift)

| خطر | چه چیزی اینجا کمک می‌کند | کار شما |
|---|---|---|
| عدد ساختگی | کنترل عددها، ابزار `calculate` به‌جای حساب ذهنی، جدول‌هایی که از مدل رد نمی‌شوند | در لاگ دنبال `cannot be shown` بگردید |
| ستون یا جدول ساختگی | نگهبان و PostgreSQL آن را رد می‌کنند و مدل دلیلش را می‌گیرد | کد خطاهای هر ابزار را زیر نظر بگیرید |
| عدد درست برای سؤال اشتباه | اولویت گزارش‌های تأییدشده، ذکر بازه و فرض‌ها در هر جواب، و بخش «چطور حساب شد؟» در صفحه | سؤال‌های واقعی با جواب معلوم جمع کنید و بعد از هر تغییر مدل، راهنما یا view دوباره بپرسید |
| view عوض می‌شود و راهنما نه | PostgreSQL اجازه نمی‌دهد ستونی که یک view از آن استفاده می‌کند حذف شود. `ShopViewsIT` پایگاه داده، نگهبان و راهنما را مقایسه می‌کند | هر سه را در یک commit تغییر دهید |
| روش محاسبه‌ی یک گزارش عوض می‌شود | کلید جواب‌های ذخیره‌شده | مقدار `reporter.agent.answer-version` را بالا ببرید |

مدل قطعی (deterministic) نیست. پیش از اعتماد به یک مدل یا راهنمای جدید، هر سؤال آزمایشی را چند بار بپرسید.

### پایش و ردیابی (Monitoring و Tracing)

**در لاگ**، هر خطی که به یک سؤال مربوط است شناسه‌ی همان اجرا (run) را دارد. متن خود سؤال هیچ‌وقت لاگ نمی‌شود.

</div>

```
INFO  run=8cb110aa-... RunWorker  : Run started for business 2 (free SQL: true)
INFO  run=8cb110aa-... ToolGate   : Step 2: the model gets the error SQL_ERROR: PostgreSQL says: ...
INFO  run=8cb110aa-... RunWorker  : Run ended with ANSWER (CERTIFIED): RunCost[modelCalls=3, ...]
```

<div dir="rtl">

برای لاگ JSON که شناسه‌ی اجرا را در یک فیلد جدا دارد، `LOGGING_STRUCTURED_FORMAT_CONSOLE=ecs` را تنظیم کنید. برای دیدن تک‌تک قدم‌ها، `LOGGING_LEVEL_COM_AGENTICREPORTER_AGENT=debug` را تنظیم کنید.

**در پایگاه داده**، جدول‌های `run` و `run_step` هر سؤال را با قدم‌ها، ورودی‌ها، SQL اجراشده، مدت، توکن و هزینه نگه می‌دارند.

</div>

```sql
-- cost, speed and failures per day
SELECT started_at::date AS day, count(*) AS runs, count(*) FILTER (WHERE status = 'FAILED') AS failed,
       round(sum(cost_usd), 2) AS dollars,
       percentile_cont(0.95) WITHIN GROUP (ORDER BY extract(epoch FROM finished_at - started_at)) AS p95_seconds
FROM run WHERE model IS NOT NULL GROUP BY 1 ORDER BY 1 DESC;

-- which tool fails, and how
SELECT tool, error_code, count(*) FROM run_step WHERE status = 'ERROR' GROUP BY 1, 2 ORDER BY 3 DESC;
```

<div dir="rtl">

**از راه HTTP**، مسیر `/actuator/health` باز است و `/actuator/metrics` فقط برای نقش `STAFF`. مسیر `GET /api/v1/admin/runs` جواب‌هایی با امتیاز بد و یک نمونه‌ی تصادفی را نشان می‌دهد، و `GET /api/v1/admin/gaps` چیزهایی را که کاربرها خواسته‌اند و سیستم نداشته است.

برای این موارد هشدار بگذارید: سهم اجراهای ناموفق، هزینه‌ی روزانه، صدک ۹۵ مدت پاسخ، و سهم جواب‌هایی که کنترل عددها ردشان کرده است.

### حریم خصوصی

ارائه‌دهنده‌ی مدل این‌ها را می‌گیرد: سؤال، جواب‌های قبلی گفت‌وگو، و ۲۰ سطر اول هر نتیجه همراه با نام محصول‌ها، شعبه‌ها و کارمندها. نام و ایمیل مشتری‌ها هیچ‌وقت ارسال نمی‌شود. قراردادی انتخاب کنید که آموزش مدل با داده‌ی شما را منع کند، و این موضوع را به کاربرها بگویید.

<a id="api"></a>

## API

</div>

```
POST /api/v1/questions                      ask, answers at once with a run id
GET  /api/v1/runs/{id}                      state and answer as JSON
GET  /api/v1/runs/{id}/events               progress and answer as server-sent events
GET  /api/v1/runs/{id}/steps                how the answer was calculated
GET  /api/v1/runs/{id}/results/{r}?page=0   the rows of a table, also as {r}.xlsx
POST /api/v1/runs/{id}/cancel               stop
POST /api/v1/runs/{id}/feedback             rate the answer
GET  /api/v1/quick-questions                the buttons of the page
GET  /api/v1/conversations                  the history
GET  /api/v1/reports/sales                  also products, margins, cancellations, transactions, orders: reports without AI
GET  /api/v1/admin/gaps, /api/v1/admin/runs for our own people
```

<div dir="rtl">

هر درخواست به یک bearer token نیاز دارد. در محیط توسعه، `POST /api/v1/dev/token` بدون رمز یک توکن می‌دهد.

<a id="state"></a>

## وضعیت پروژه

تست‌های خودکار همه‌ی چیزهایی را که اینجا توضیح داده شده با یک مدل ساختگی پوشش می‌دهند. با مدل واقعی فقط یک نگاه اولیه انجام شده است: ده سؤال درباره‌ی یک دامنه‌ی نمونه‌ی قبلی، با همین حلقه، نگهبان و قفل داده. ارقام درست بودند، ولی جواب سؤال‌های «چرا» همیشه همه‌ی علت‌ها را نمی‌گفت. دامنه‌ی نمونه‌ی فعلی هنوز با مدل واقعی امتحان نشده و تست بار (load test) هم انجام نشده است. اینکه جواب‌های آماده و use caseها چقدر هزینه و زمان را کم می‌کنند هم اندازه‌گیری نشده است. جزئیات در [What is proven and what is not](docs/ARCHITECTURE.md#what-is-proven-and-what-is-not) آمده است.

<a id="license"></a>

## مجوز

[Apache License 2.0](LICENSE). می‌توانید از این کد استفاده کنید، آن را تغییر دهید و بفروشید. متن مجوز و یادداشت‌های حق نشر را نگه دارید و بنویسید چه چیزی را تغییر داده‌اید.

</div>
