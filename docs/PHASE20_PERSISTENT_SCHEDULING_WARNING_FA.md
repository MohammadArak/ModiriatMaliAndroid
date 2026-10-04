# مرحله۲۰ — checkpoint هشدار ثبت درخواست

مبنا: head60701ee96a26a225e4484d40931a63d0832d497c وtreea4d82a14b1d0dfed76797db0055821c6b875f14d مرحله۱۹؛ تمام۳۸۵ فایل/mode باGitHub زنده تطبیق شدند. این مرحله هنوز build/آزمون/APK تأییدشده ندارد. Android build فقطGitHub self-hosted linux/x64 است.

وضعیت retryNeeded یا requesting هرکانال به‌صورت uncertainty ذخیره می‌شود. file فقط۴بایت شامل magic/version و دوflag دارد؛ version هر event صرفاًRAM است. هیچ SMS،exceptiontext،شناسهprofile،کلید،مبلغ،رکوردمالی یاrequestID ذخیره نمی‌شود. file sync-scheduling-checkpoint.bin درnoBackupFilesDir همین نصب است؛ درsyncwire/CSV/export/backup دستی وارد نشده وbackup/systemtransfer نیز آن را انتقال نمی‌دهد. schema۱۰ و دیتابیس مالی تغییر ندارند.

SyncOperationMonitor درadmit/finish شمارهٔ event افزایشی و snapshot authoritative می‌سازد و callback را بیرون قفل اجرا می‌کند. Journal فقط رویexecutor تک‌نخی IO فایل را می‌خواند/می‌نویسد؛ دادهٔ قبلی قبل ازeventهای تازه خوانده می‌شود، ترتیب هرکانال مستقل است و event دیررس باversion قدیمی رد می‌شود. نتیجهٔ موفق یککانال وضعیت کانال دیگر را پاک نمی‌کند. دوباره‌نویسی مقدار یکسان حذف می‌شود، ولی پس ازخطایIO retry نوشتن ممکن است. AtomicFile وreadback replacement استفاده شده؛ checkpoint دارای ضمانتpowerloss/real-time نیست.

راه‌اندازی ازهمانensureCheckpoint درSyncScheduler انجام می‌شود؛ factory فایل وnoBackupFilesDir فقطدرexecutorIO استفاده می‌شود. loader flags قبلی را بهmonitorهای هنوزبدونrequest بازمی‌گرداند؛ هنگامpending تازه، uncertainty قبلی را حفظ می‌کند ولی busy را تغییر نمی‌دهد؛ موفقیت تازه هرگزباrestore قدیمی برنمی‌گردد. restoreduncertainty به‌صورتretry=true/busy=false است؛ busyprocessقبلی وFutureقدیمی بازیابی نمی‌شوند. sync فوری خودکار اضافه نشده؛ startupperiodic سابق همچنان وجود دارد. موعد۶۰ثانیه وlatecallbackguard مرحله۱۹ حفظ‌اند.

فایلmissing healthyفرض می‌شود؛corrupt/unknownversion/truncated/oversize وordinaryread/writefailure به‌صورتهشدار محافظه‌کارانه ظاهر می‌شوند. warningstorageFailure باstate مشترک ترکیب می‌شود، ولی به شکستذخیره‌مالی تبدیل نمی‌شود. executorRejected نیز هشدار می‌دهد. cancellation/Error پنهان نمی‌شوند. درdiskerror دوام هشدار قابل تضمین نیست.

محدودیت اصلی: نوشتنasync است؛ فقطcheckpoint تکمیل‌شده پایدار است. kill ناگهانی پیش ازنوشتن می‌تواند آخرینwarning/pending را ازدست بدهد؛ دادهٔ مالیpending ازcommit قبلی مستقل باقی است. این مرحلهaftercommit hook برایtransaction خارجی یاblocking synchronoussubmit/listener،مهاجرتیاreleaseacceptance انجام نمی‌دهد. هشدارinjectedrepository مستقل که ازSyncScheduler واقعی عبور نکند همچنانRAM است. فایلapp-global است و باclearData/uninstall حذف می‌شود؛ انتقالbackup آن به نصبدیگر عمداً انجام نمی‌شود.

۱۷hostjournal برایasyncrestore/race/order/channel/IOFailure/rejectedexecutor/cancellation/Error و۸hostAndroidAtomicFile برای۴بایت،recreation،corruption وabort آماده‌اند.۸native معادل فقط درمحیطnative باید اجرا شوند؛ فعلاًادعایموفقیت نداریم.۲UI برای restoredwarning/font2/320dp/حداقل48dp وlateRestore بادوPNG جدید آماده‌اند. هیچ تستیاfixtureSMSواقعی ندارد.

باقی‌مانده: native/fileprocessdeath/SQLCiphermigration/concurrencyexecution،نصب/ارتقا/اعلان/WorkManager واقعی،TalkBack/navigation،syncدودستگاه باconflictbothversions/userchoice،قراردادtransactionخارجی،blocking synchronousAPI،durability window پیش ازIO وپذیرشانتشار. PR45draft وmain/release/deploy/runneradmin بدونتغییرند.

مرجع:[AtomicFile](https://developer.android.com/reference/android/util/AtomicFile) و[noBackupFilesDir](https://developer.android.com/reference/android/content/Context#getNoBackupFilesDir()).
