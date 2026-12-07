import base64
home=base64.b64encode(open('home.jpg','rb').read()).decode()
CSS="""
*{box-sizing:border-box;margin:0}
body{width:1080px;height:1920px;font-family:'Noto Kufi Arabic','DejaVu Sans';background:linear-gradient(160deg,#6a5bff,#3a2dd1);color:#fff;overflow:hidden;position:relative}
.cap{padding:70px 60px 0;text-align:center;direction:rtl}
.cap h1{font-size:64px;line-height:1.35;font-weight:700}
.cap h2{font-size:36px;font-weight:400;opacity:.9;margin-top:18px;direction:ltr}
.phone{position:absolute;left:190px;top:430px;width:700px;height:1380px;border-radius:70px;background:#111;padding:16px;box-shadow:0 40px 90px rgba(0,0,0,.45)}
.scr{width:100%;height:100%;border-radius:56px;background:#F5F6FB;overflow:hidden;color:#1B1D2A;position:relative;direction:rtl}
.hdr{background:linear-gradient(135deg,#6a5bff,#3a2dd1);color:#fff;padding:60px 36px 36px;border-radius:0 0 50px 50px}
.hdr b{font-size:44px;display:block}.hdr span{font-size:24px;opacity:.8}
.note{position:absolute;bottom:26px;left:0;right:0;text-align:center;font-size:24px;opacity:.75;direction:ltr}
.btn{border-radius:40px;padding:22px;text-align:center;font-size:28px;border:3px solid #6b6f85;color:#5B4BFF}
.pri{background:#5B4BFF;color:#fff;border:none}
.paper{position:absolute;background:#fff;box-shadow:0 8px 26px rgba(0,0,0,.2)}
.ln{height:12px;background:#cfd3df;border-radius:6px;margin:16px 0}
.h{position:absolute;width:38px;height:38px;border-radius:50%;background:#00C2A8;border:5px solid #fff}
.row{background:#fff;border-radius:28px;padding:26px;margin:18px 28px;display:flex;justify-content:space-between;font-size:28px;box-shadow:0 4px 14px rgba(0,0,0,.08)}
.row small{display:block;color:#6b6f85;font-size:22px;margin-top:6px}
"""
def page(n,ar,en,inner,note="نموذج توضيحي بمستند تجريبي · Sample illustration, sample document"):
    return f"<html><meta charset=utf-8><style>{CSS}</style><body><div class=cap><h1>{ar}</h1><h2>{en}</h2></div><div class=phone><div class=scr>{inner}</div></div><div class=note style='bottom:50px;color:#fff'>Sample illustration with sample data · نموذج توضيحي ببيانات تجريبية</div></body></html>"
def hd(t,s=""): return f"<div class=hdr><b>{t}</b><span>{s}</span></div>"
def foot(): return "<div style='position:absolute;bottom:0;left:0;right:0;padding:20px 24px;background:#fff;display:flex;gap:18px;direction:rtl'><div class='btn pri' style='flex:1'>تحويل</div><div class=btn style='flex:1'>إضافة صور</div></div>"
S={}
S[1]=page(1,"حوّل صورك إلى PDF بدون إنترنت","Photos to PDF, fully offline",f"<img src='data:image/jpeg;base64,{home}' style='width:100%;height:100%;object-fit:cover;object-position:top'>")
# scanner
S[2]=page(2,"ماسح مستندات بقص تلقائي للحواف","Document scanner with auto edge detection",
 hd("ماسح المستندات","اسحب النقاط الأربع لضبط الحواف")+
 "<div style='position:absolute;top:300px;left:0;right:0;bottom:200px;background:#2a2c3a'>"
 "<div class=paper style='left:120px;top:90px;width:420px;height:700px;transform:rotate(-4deg)'><div style='padding:40px'><div class=ln style='width:60%;height:20px;background:#9aa0b5'></div><div class=ln></div><div class=ln></div><div class=ln style='width:80%'></div><div class=ln></div><div class=ln></div><div class=ln style='width:70%'></div><div class=ln></div><div class=ln></div><div class=ln style='width:90%'></div><div class=ln></div></div></div>"
 "<div class=h style='left:92px;top:70px'></div><div class=h style='left:520px;top:42px'></div><div class=h style='left:545px;top:760px'></div><div class=h style='left:70px;top:790px'></div></div>"
 "<div style='position:absolute;bottom:26px;left:24px;right:24px;display:flex;gap:16px;direction:rtl'><div class='btn pri' style='flex:1'>قص وحفظ</div><div class=btn style='flex:1'>فلتر الإضاءة</div></div>")
S[3]=page(3,"وضع بطاقة الهوية: الوجه والظهر في صفحة واحدة","ID-card mode: front and back on one page",
 hd("بطاقة الهوية","وجه وظهر البطاقة على صفحة واحدة")+
 "<div class=paper style='left:90px;top:330px;width:520px;height:800px;border-radius:8px'>"
 "<div style='margin:50px auto 30px;width:420px;height:260px;border-radius:18px;background:linear-gradient(135deg,#e8e6ff,#c9f4ee);border:2px solid #cfd3df;padding:24px;color:#6b6f85;font-size:20px;text-align:center'>بطاقة تجريبية · SAMPLE<div class=ln style='margin-top:40px'></div><div class=ln></div><div class=ln style='width:50%'></div></div>"
 "<div style='margin:30px auto;width:420px;height:260px;border-radius:18px;background:linear-gradient(135deg,#c9f4ee,#e8e6ff);border:2px solid #cfd3df;padding:24px;color:#6b6f85;font-size:20px;text-align:center'>ظهر البطاقة · BACK<div class=ln style='margin-top:40px'></div><div class=ln style='width:70%'></div></div></div>"+foot())
S[4]=page(4,"قلّل حجم الملف لحجم تختاره","Shrink your PDF to a target size",
 hd("تصغير الحجم","اختر الحجم المطلوب")+
 "<div style='margin:50px 40px;background:#fff;border-radius:34px;padding:40px;font-size:30px'>الحجم الحالي<b style='float:left;font-size:36px'>8.4 MB</b><hr style='margin:30px 0;border:1px solid #eee'>الحجم المطلوب<b style='float:left;font-size:36px;color:#5B4BFF'>1.0 MB</b>"
 "<div style='margin-top:50px;height:16px;border-radius:8px;background:#EEEBFF'><div style='width:25%;height:16px;border-radius:8px;background:#5B4BFF'></div></div><div style='margin-top:50px;text-align:center;color:#00a38c;font-size:32px'>تم التصغير إلى 0.97 MB ✓</div></div>"
 "<div style='position:absolute;bottom:26px;left:24px;right:24px'><div class='btn pri'>تصغير</div></div>")
S[5]=page(5,"مكتبة ملفات بمجلدات وبحث","File library with folders and search",
 hd("ملفاتي","بحث وتنظيم في مجلدات")+
 "<div style='margin:26px 28px;background:#fff;border-radius:34px;padding:20px 28px;font-size:26px;color:#6b6f85'>ابحث في الملفات</div>"
 "<div class=row><div>دراسة<small>3 ملفات</small></div><div>›</div></div><div class=row><div>أوراق شخصية<small>2 ملفات</small></div><div>›</div></div>"
 "<div class=row><div>تقرير-نموذج.pdf<small>1.2 MB · اليوم</small></div><div>⋮</div></div><div class=row><div>مستند-تجريبي.pdf<small>0.8 MB · أمس</small></div><div>⋮</div></div>")
S[6]=page(6,"قفل PDF بكلمة سر · بدون علامة مائية","Password-protect PDFs. No watermark, ever",
 hd("حماية بكلمة سر","")+
 "<div style='margin:60px 40px;background:#fff;border-radius:34px;padding:40px;font-size:30px'>كلمة السر<div style='margin-top:20px;border:3px solid #5B4BFF;border-radius:22px;padding:22px'>••••••••</div><div style='margin-top:40px;color:#6b6f85;font-size:24px'>لن يُفتح الملف إلا بكلمة السر. كل شيء يتم على جهازك بدون إنترنت.</div></div>"
 "<div style='position:absolute;bottom:26px;left:24px;right:24px'><div class='btn pri'>حفظ الملف المحمي</div></div>")
for k,v in S.items(): open(f'p{k}.html','w').write(v)
