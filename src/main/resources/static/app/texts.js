// The words of the page itself. Answers come in the language of the question.

const TEXTS = {
    en: {
        user: 'User', newConversation: 'New conversation', conversations: 'Earlier conversations', placeholder: 'Ask about your business …', send: 'Ask', stop: 'Stop',
        welcome: 'What would you like to know?', welcomeText: 'Ask in your own words, or choose one of the questions below.',
        working: 'I am looking at your data …', certified: 'Checked report', certifiedHelp: 'All figures come from ready-made reports with fixed definitions.',
        computed: 'Calculated for this question', computedHelp: 'At least one figure comes from a query that was written for this question. Look at the steps if it matters.',
        answeredOn: day => `Answered on ${day}, the data is unchanged since then`, how: 'How was this calculated?', good: 'Good answer', bad: 'Bad answer', thanks: 'Thank you',
        cancelled: 'Stopped.', excel: 'Excel', rows: n => n === '1' ? '1 row' : `${n} rows`, cut: n => `Only the first ${n} rows. There are more`, page: (p, n) => `Page ${p} of ${n}`, next: 'Next', previous: 'Back',
        asTable: 'Show as table', asChart: 'Show as chart', gone: 'This table is no longer stored. Please ask again.', others: 'Others',
        noLogin: 'Please open this page from your restaurant software. There is no login here.', connection: 'The connection was lost. Please load the page again.',
        yes: 'Yes', no: 'No'
    },
    fa: {
        user: 'کاربر', newConversation: 'گفت‌وگوی تازه', conversations: 'گفت‌وگوهای قبلی', placeholder: 'درباره‌ی کسب‌وکارتان بپرسید …', send: 'بپرس', stop: 'توقف',
        welcome: 'چه چیزی می‌خواهید بدانید؟', welcomeText: 'با زبان خودتان بپرسید، یا یکی از سؤال‌های پایین را انتخاب کنید.',
        working: 'دارم داده‌هایتان را نگاه می‌کنم …', certified: 'گزارش تأییدشده', certifiedHelp: 'همه‌ی رقم‌ها از گزارش‌های آماده با تعریف ثابت آمده‌اند.',
        computed: 'محاسبه‌شده برای همین سؤال', computedHelp: 'دست‌کم یک رقم از کوئری‌ای آمده که برای همین سؤال نوشته شده است. اگر تصمیم مهمی می‌گیرید، مراحل را ببینید.',
        answeredOn: day => `این جواب در ${day} داده شده و داده‌ها از آن زمان تغییر نکرده‌اند`, how: 'چطور حساب شد؟', good: 'جواب خوب', bad: 'جواب بد', thanks: 'ممنون',
        cancelled: 'متوقف شد.', excel: 'اکسل', rows: n => `${n} ردیف`, cut: n => `فقط ${n} ردیف اول. ردیف‌های بیشتری هم هست`, page: (p, n) => `صفحه‌ی ${p} از ${n}`, next: 'بعدی', previous: 'قبلی',
        asTable: 'نمایش جدول', asChart: 'نمایش نمودار', gone: 'این جدول دیگر نگهداری نمی‌شود. لطفاً دوباره بپرسید.', others: 'بقیه',
        noLogin: 'لطفاً این صفحه را از داخل نرم‌افزار رستوران خود باز کنید. اینجا صفحه‌ی ورود ندارد.', connection: 'ارتباط قطع شد. لطفاً صفحه را دوباره باز کنید.',
        yes: 'بله', no: 'خیر'
    }
};

export const texts = locale => TEXTS[locale.split('-')[0]] || TEXTS.en;
