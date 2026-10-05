# مرحله۲۰ — checkpoint هشدار ثبت درخواست

مبنا: head60701ee96a26a225e4484d40931a63d0832d497c وtreea4d82a14b1d0dfed76797db0055821c6b875f14d مرحله۱۹؛ تمام۳۸۵ فایل/mode باGitHub زنده تطبیق شدند. ساخت APK و آزمون‌های میزبان این مرحله طبق شواهد زیر تأیید شدند؛ پذیرش دستگاه هنوز باز است. Android build فقطGitHub self-hosted linux/x64 است.

وضعیت retryNeeded یا requesting هرکانال به‌صورت uncertainty ذخیره می‌شود. file فقط۴بایت شامل magic/version و دوflag دارد؛ version هر event صرفاًRAM است. هیچ SMS،exceptiontext،شناسهprofile،کلید،مبلغ،رکوردمالی یاrequestID ذخیره نمی‌شود. file sync-scheduling-checkpoint.bin درnoBackupFilesDir همین نصب است؛ درsyncwire/CSV/export/backup دستی وارد نشده وbackup/systemtransfer نیز آن را انتقال نمی‌دهد. schema۱۰ و دیتابیس مالی تغییر ندارند.

SyncOperationMonitor درadmit/finish شمارهٔ event افزایشی و snapshot authoritative می‌سازد و callback را بیرون قفل اجرا می‌کند. Journal فقط رویexecutor تک‌نخی IO فایل را می‌خواند/می‌نویسد؛ دادهٔ قبلی قبل ازeventهای تازه خوانده می‌شود، ترتیب هرکانال مستقل است و event دیررس باversion قدیمی رد می‌شود. نتیجهٔ موفق یککانال وضعیت کانال دیگر را پاک نمی‌کند. دوباره‌نویسی مقدار یکسان حذف می‌شود، ولی پس ازخطایIO retry نوشتن ممکن است. AtomicFile وreadback replacement استفاده شده؛ checkpoint دارای ضمانتpowerloss/real-time نیست.

راه‌اندازی ازهمانensureCheckpoint درSyncScheduler انجام می‌شود؛ factory فایل وnoBackupFilesDir فقطدرexecutorIO استفاده می‌شود. loader flags قبلی را بهmonitorهای هنوزبدونrequest بازمی‌گرداند؛ هنگامpending تازه، uncertainty قبلی را حفظ می‌کند ولی busy را تغییر نمی‌دهد؛ موفقیت تازه هرگزباrestore قدیمی برنمی‌گردد. restoreduncertainty به‌صورتretry=true/busy=false است؛ busyprocessقبلی وFutureقدیمی بازیابی نمی‌شوند. sync فوری خودکار اضافه نشده؛ startupperiodic سابق همچنان وجود دارد. موعد۶۰ثانیه وlatecallbackguard مرحله۱۹ حفظ‌اند.

فایلmissing healthyفرض می‌شود؛corrupt/unknownversion/truncated/oversize وordinaryread/writefailure به‌صورتهشدار محافظه‌کارانه ظاهر می‌شوند. warningstorageFailure باstate مشترک ترکیب می‌شود، ولی به شکستذخیره‌مالی تبدیل نمی‌شود. executorRejected نیز هشدار می‌دهد. cancellation/Error پنهان نمی‌شوند. درdiskerror دوام هشدار قابل تضمین نیست.

محدودیت اصلی: نوشتنasync است؛ فقطcheckpoint تکمیل‌شده پایدار است. kill ناگهانی پیش ازنوشتن می‌تواند آخرینwarning/pending را ازدست بدهد؛ دادهٔ مالیpending ازcommit قبلی مستقل باقی است. این مرحلهaftercommit hook برایtransaction خارجی یاblocking synchronoussubmit/listener،مهاجرتیاreleaseacceptance انجام نمی‌دهد. هشدارinjectedrepository مستقل که ازSyncScheduler واقعی عبور نکند همچنانRAM است. فایلapp-global است و باclearData/uninstall حذف می‌شود؛ انتقالbackup آن به نصبدیگر عمداً انجام نمی‌شود.

۱۷hostjournal برایasyncrestore/race/order/channel/IOFailure/rejectedexecutor/cancellation/Error و۸hostAndroidAtomicFile برای۴بایت،recreation،corruption وabort آماده‌اند.۸native معادل فقط درمحیطnative باید اجرا شوند؛ ۲۵host و۲UI جدید موفق‌اند؛۸native جدید صرفاً کامپایل شده‌اند.۲UI برای restoredwarning/font2/320dp/حداقل48dp وlateRestore بادوPNG جدید آماده‌اند. هیچ تستیاfixtureSMSواقعی ندارد.

باقی‌مانده: native/fileprocessdeath/SQLCiphermigration/concurrencyexecution،نصب/ارتقا/اعلان/WorkManager واقعی،TalkBack/navigation،syncدودستگاه باconflictbothversions/userchoice،قراردادtransactionخارجی،blocking synchronousAPI،durability window پیش ازIO وپذیرشانتشار. PR45draft وmain/release/deploy/runneradmin بدونتغییرند.

مرجع:[AtomicFile](https://developer.android.com/reference/android/util/AtomicFile) و[noBackupFilesDir](https://developer.android.com/reference/android/content/Context#getNoBackupFilesDir()).


## شواهد نهایی

ساخت `e7f0773ce4614e805b1d6e1355945fa0b33d6d53` و tree `157d84cec847cf327aba7056a4000c5820b57d26`؛ [اجرای خودمیزبان](https://github.com/MohammadArak/ModiriatMaliAndroid/actions/runs/37206142306) روی linux/x64. ۳۷۱ آزمون میزبان در۶۳کلاس،۴۸سرور،۹ابزارCI و۶۸رابط در۱۰کلاس با failure/error/skip صفر موفق‌اند. تمام۲۵method جدید میزبان و۲method رابط با source وXML واقعی تطبیق شدند.۱۷Journal تست executorمصنوعی وflags-only دارند؛۸File میزبان ازAndroidAtomicFile زیرRobolectric روی فایلsynthetic استفاده می‌کنند. UI بازیابی بهmonitor تزریق می‌شود؛ این شواهد coldstart/processkill یاWorkManager گوشی نیستند.

debug/release Kotlin،Room/KSP،lintRelease،schema10 وهر دوAPK موفق‌اند؛schema وdebugsignature باphase19 برابرند. package مستقلcom.personal.financemanager.experimental،2.6.0-test/code27،min26/target36/compile37. digestGitHub،CRC/checksum تمامartifactmembers،BUILD_ID،XML وامضا کنترل شدند. SHA256APK `cc82cccd1d8db76b9bde3799ea3318cf37ec8d74951944a64088f96c54359bda`؛ instrumentation `358779f66463703eabe75de064d9e222242c2315b6e27b8264ea30e47d00eade`. نصب/ارتقا هنوز پذیرفته نشده.

۵۰PNG: 45 باphase19 بایت‌به‌بایت برابر و5 جدید/تغییرکرده مشاهده شد؛component/semantics هستند،نهTalkBack/navigation واقعی.۶benchmark تازه۲۰هزاررکورد مصنوعی فقط الگوریتم میزبان را می‌سنجند؛SQLCipher/import/UI گوشی تأیید نیست.

کلworkflow فقطدرgate اجباریKVM باpermission_denied/errno13 شکست خورد.۹۳native در۱۳کلاس کامپایل ونامclass/method درinstrumentationDEX تأیید شدند؛صفر اجرا وdeviceAcceptance=False.۸native تازه فایلsynthetic معادلcontractمیزبان‌اند؛حذفfixture فقطهمانفایل خصوصی وsidecarهاست،نهcheckpoint واقعیبرنامه. gate ضعیف وrunnerpermission تغییر نکرد.۹CIمحلی و۹runner جمع نشده‌اند.

پس ازbuild فقط۳سند جاری تکمیل می‌شوند؛سایر۳۸۸از۳۹۱فایل باsource آزموده‌شده برابرند. head/tree نهایی وبازخوانیref درgit-push-verification.json؛CURRENTکنارAPK مرجع تازه‌تر ازsnapshotartifact است. بسته باpatch واقعی رویکپیphase19 و تطبیق۳۹۱بایت/mode ساخته می‌شود. SMS/XML/private corpus واردGit/CI/fixture/تحویل نشده. PR45draft وmain/release/deploy/runneradmin بدونتغییرند.
