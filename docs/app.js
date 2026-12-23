(function () {
  'use strict';

  /* ---------- Arabic text (English is read from the page) ---------- */
  var AR = {
    'skip': 'تخطَّ إلى المحتوى',
    'nav.problem': 'المشكلة', 'nav.demo': 'التجربة', 'nav.how': 'كيف يعمل', 'nav.screens': 'الشاشات', 'nav.results': 'النتائج', 'nav.code': 'الكود المصدري',
    'hero.eyebrow': 'مشروع تخرج (بكالوريوس تقنية المعلومات)',
    'hero.h1a': 'أطفئ الكاميرا', 'hero.h1b': 'حيث يهم ذلك.',
    'hero.lede': 'يمنع CamShield الكاميرا في جميع التطبيقات على أجهزة أندرويد التابعة للجهة عندما تكون داخل منطقة محظورة، ويعيد تشغيلها تلقائيًا عند الخروج منها. دون أجهزة إضافية، ودون الحاجة لجمع الجوالات عند الباب.',
    'hero.cta1': 'جرّب التجربة التفاعلية', 'hero.cta2': 'شاهد الفيديو', 'hero.cta3': 'الكود المصدري',
    'hero.fine': 'طُوِّر واختُبر على جوال أندرويد حقيقي · جامعة الإمام محمد بن سعود الإسلامية · 2026',
    'hero.in': 'داخل منطقة', 'hero.locked': 'مقفلة', 'hero.out': 'خارجها', 'hero.unlocked': 'مفتوحة',
    'prob.eyebrow': 'المشكلة',
    'prob.h2': 'صورة واحدة تكفي لتسريب ما تحميه الغرفة.',
    'prob.k1': 'المطلوب', 'prob.h1': 'لا تصوير في الغرف الحساسة', 'prob.p1': 'حماية تعمل وحدها، ويبقى الجوال مفيدًا في كل مكان آخر.',
    'prob.k2': 'الواقع', 'prob.h2b': 'لافتات وتعليمات وخزائن', 'prob.p2': 'التعليمات تُنسى، والحراس لا يستطيعون مراقبة الجميع، والخزائن تأخذ الجوال كله.',
    'prob.k3': 'النتيجة', 'prob.h3': 'تسريبات لا يمكن استرجاعها', 'prob.p3': 'الأبحاث ومخططات الأمن وبيانات المرضى والوثائق السرية قد تخرج من المبنى في ثوانٍ.',
    'demo.eyebrow': 'تجربة تفاعلية',
    'demo.h2': 'حرّك الجوال، وراقب الكاميرا.',
    'demo.sub': 'اسحب الجوال على الخريطة. كل 5 ثوانٍ يتخذ التطبيق الحقيقي القرار نفسه من موقع الجوال.',
    'demo.zone': 'منطقة محظورة',
    'demo.acc': 'دقة GPS', 'demo.fake': 'تطبيق موقع وهمي مُشغَّل',
    'demo.note': 'محاكاة لقاعدة القرار في CamShield، ولا تستخدم موقعك.',
    'demo.rule': 'قاعدة القرار (كل 5 ثوانٍ)', 'demo.raycast': 'خوارزمية Ray casting',
    'rule.1': 'اكتشاف موقع وهمي', 'rule.2': 'داخل منطقة مفعّلة', 'rule.3': 'المسافة إلى الحد ≤ دقة GPS', 'rule.4': 'غير ذلك',
    'how.eyebrow': 'كيف يعمل',
    'how.h2': 'ثلاثة أجزاء تعمل بتزامن.',
    'how.h1': 'لوحة تحكم المسؤول', 'how.p1': 'يرسم المسؤول المناطق المحظورة كمضلعات على الخريطة، ويربط جوالات الجهة برمز اقتران لمرة واحدة، ويتابع حالة الكاميرا وأحداث الدخول والخروج لحظيًا.',
    'how.h2c': 'السحابة', 'how.p2': 'يُبقي Firebase المناطق والأجهزة والأحداث متزامنة لحظيًا. وقواعد الأمان تسمح فقط للمسؤولين المعتمدين بتعديل المناطق، ورموز الاقتران يُتحقق منها على الخادم.',
    'how.h3': 'الجوال المُدار', 'how.p3': 'يعمل التطبيق كمالك للجهاز (Device Owner). يتحقق من الموقع كل 5 ثوانٍ، ويختبره مع كل منطقة بخوارزمية Ray casting مع هامش أمان حسب دقة GPS، ثم يمنع الكاميرا في جميع التطبيقات.',
    'how.hardh': 'صعب التحايل عليه',
    'how.c1': 'لا يمكن حذفه أو إيقافه إجباريًا',
    'how.c2': 'يكتشف تطبيقات الموقع الوهمي، وتبقى الكاميرا مقفلة',
    'how.c3': 'بدون إنترنت؟ المناطق محفوظة على الجوال، فيبقى مقفلًا',
    'how.c4': 'الكاميرا المفتوحة تصير سوداء عند بدء القفل',
    'scr.eyebrow': 'الشاشات',
    'scr.h2': 'من خريطة المسؤول إلى الجوال في يدك.',
    'scr.c1': 'رسم منطقة محظورة على الخريطة', 'scr.c2': 'ربط جوال برمز اقتران لمرة واحدة',
    'scr.c3': 'داخل المنطقة: الكاميرا مقفلة', 'scr.c4': 'خارجها: الكاميرا مفتوحة',
    'scr.c5': 'فتح تطبيق الكاميرا مرفوض', 'scr.c6': 'زرّا الحذف والإيقاف الإجباري معطّلان',
    'scr.vh': 'CamShield في 30 ثانية', 'scr.vp': 'المشكلة، والفكرة، وتجربة الجوال الحقيقي، والنتائج.',
    'res.eyebrow': 'النتائج',
    'res.h2': 'مُختبَر برمجيًا وعلى جوال حقيقي.',
    'res.s1': 'اختبار وحدة ناجح', 'res.s2': 'اختبار لقواعد الأمان', 'res.s3': 'اختبار للاقتران', 'res.s4': 'لفحص الجوال مقابل 20 منطقة',
    'res.c1': 'فحص المضلع صحيح للمناطق المحدّبة والمقعّرة وغير الصالحة',
    'res.c2': 'على بعد 5 م خارج الحد: مقفل عند دقة 12 م، ومفتوح عند 3 م',
    'res.c3': 'جوال حقيقي: كل تطبيقات الكاميرا ممنوعة داخل المنطقة',
    'res.c4': 'جوال حقيقي: يبقى مقفلًا مع الموقع الوهمي وبدون إنترنت',
    'stack.eyebrow': 'التقنيات',
    'foot.team': 'من تطوير <a href="https://www.linkedin.com/in/alotaibi-sultanah" target="_blank" rel="noopener">سلطانة العتيبي</a> و<a href="https://www.linkedin.com/in/taif-alshahrani-1aba66324/" target="_blank" rel="noopener">طيف الشهراني</a>، بإشراف هند الحديثي · جامعة الإمام محمد بن سعود الإسلامية',
    'foot.c': '© 2026 سلطانة العتيبي وطيف الشهراني.'
  };
  var EN = {};
  var nodes = Array.prototype.slice.call(document.querySelectorAll('[data-i18n]'));
  nodes.forEach(function (el) { EN[el.getAttribute('data-i18n')] = el.innerHTML; });

  var STATUS = {
    en: { locked: 'Camera locked', unlocked: 'Camera unlocked',
          r1: 'Fake GPS detected', r2: 'Inside the restricted zone', r3: 'Too close to the edge for this GPS accuracy', r4: 'Outside all zones',
          ray: function (n) { return n + (n === 1 ? ' crossing' : ' crossings') + ' → ' + (n % 2 ? 'odd → inside' : 'even → outside'); } },
    ar: { locked: 'الكاميرا مقفلة', unlocked: 'الكاميرا مفتوحة',
          r1: 'تم اكتشاف موقع وهمي', r2: 'داخل المنطقة المحظورة', r3: 'قريب جدًا من الحد بالنسبة لدقة GPS', r4: 'خارج كل المناطق',
          ray: function (n) { return n + ' تقاطع ← ' + (n % 2 ? 'فردي ← داخل' : 'زوجي ← خارج'); } }
  };

  var lang = 'en';
  function setLang(l) {
    lang = l;
    document.documentElement.lang = l;
    document.documentElement.dir = l === 'ar' ? 'rtl' : 'ltr';
    nodes.forEach(function (el) { var k = el.getAttribute('data-i18n'); var v = l === 'ar' ? AR[k] : EN[k]; if (v != null) el.innerHTML = v; });
    try { localStorage.setItem('camshield-lang', l); } catch (e) {}
    update();
  }
  document.getElementById('langBtn').addEventListener('click', function () { setLang(lang === 'ar' ? 'en' : 'ar'); });

  /* ---------- Demo: CamShield's decision rule ---------- */
  var svg = document.getElementById('map');
  var phone = document.getElementById('phone');
  var acc = document.getElementById('acc');
  var ray = document.getElementById('ray');
  var hits = document.getElementById('hits');
  var accRange = document.getElementById('accRange');
  var accVal = document.getElementById('accVal');
  var fake = document.getElementById('fakeGps');
  var statusEl = document.getElementById('status');
  var stTitle = document.getElementById('stTitle');
  var stReason = document.getElementById('stReason');
  var rayText = document.getElementById('rayText');
  var rules = Array.prototype.slice.call(document.querySelectorAll('#rules li'));
  var zone = document.getElementById('zone').getAttribute('points').trim().split(/\s+/).map(function (p) { var a = p.split(','); return [+a[0], +a[1]]; });
  var pos = { x: 90, y: 200 };
  var W = 700, H = 440;

  function crossings(x, y) {           // horizontal ray to the right
    var pts = [];
    for (var i = 0, j = zone.length - 1; i < zone.length; j = i++) {
      var xi = zone[i][0], yi = zone[i][1], xj = zone[j][0], yj = zone[j][1];
      if ((yi > y) !== (yj > y)) {
        var cx = xj + (y - yj) * (xi - xj) / (yi - yj);
        if (cx > x) pts.push(cx);
      }
    }
    return pts;
  }
  function edgeDistance(x, y) {
    var best = Infinity;
    for (var i = 0, j = zone.length - 1; i < zone.length; j = i++) {
      var ax = zone[j][0], ay = zone[j][1], bx = zone[i][0], by = zone[i][1];
      var dx = bx - ax, dy = by - ay, t = ((x - ax) * dx + (y - ay) * dy) / (dx * dx + dy * dy);
      t = Math.max(0, Math.min(1, t));
      var px = ax + t * dx - x, py = ay + t * dy - y;
      best = Math.min(best, Math.sqrt(px * px + py * py));
    }
    return best;
  }

  function update() {
    var a = +accRange.value;
    accVal.textContent = a + ' m';
    phone.setAttribute('transform', 'translate(' + pos.x + ',' + pos.y + ')');
    acc.setAttribute('cx', pos.x); acc.setAttribute('cy', pos.y); acc.setAttribute('r', a);
    ray.setAttribute('x1', pos.x); ray.setAttribute('y1', pos.y); ray.setAttribute('x2', W); ray.setAttribute('y2', pos.y);
    var pts = crossings(pos.x, pos.y);
    hits.innerHTML = pts.map(function (cx) { return '<circle cx="' + cx + '" cy="' + pos.y + '" r="6" fill="#FFD166"/>'; }).join('');
    var inside = pts.length % 2 === 1;
    var near = edgeDistance(pos.x, pos.y) <= a;
    var rule = fake.checked ? 1 : inside ? 2 : near ? 3 : 4;
    var s = STATUS[lang];
    var locked = rule !== 4;
    statusEl.classList.toggle('locked', locked);
    stTitle.textContent = locked ? s.locked : s.unlocked;
    stReason.textContent = s['r' + rule];
    rules.forEach(function (li) { li.classList.toggle('on', +li.getAttribute('data-r') === rule); });
    rayText.textContent = s.ray(pts.length);
    document.getElementById('phoneDot').setAttribute('fill', locked ? '#EF5350' : '#5DBB85');
    acc.setAttribute('stroke', locked ? '#EF5350' : '#5DBB85');
    acc.setAttribute('fill', locked ? 'rgba(239,83,80,.10)' : 'rgba(93,187,133,.12)');
  }

  function toSvg(e) {
    var r = svg.getBoundingClientRect();
    return { x: (e.clientX - r.left) * W / r.width, y: (e.clientY - r.top) * H / r.height };
  }
  var dragging = false;
  function move(e) {
    if (!dragging) return;
    var p = toSvg(e);
    pos.x = Math.max(16, Math.min(W - 16, p.x));
    pos.y = Math.max(28, Math.min(H - 28, p.y));
    update();
  }
  svg.addEventListener('pointerdown', function (e) {
    dragging = true; phone.classList.add('drag');
    try { svg.setPointerCapture(e.pointerId); } catch (err) {}
    move(e);
  });
  svg.addEventListener('pointermove', move);
  ['pointerup', 'pointercancel', 'lostpointercapture'].forEach(function (t) {
    svg.addEventListener(t, function () { dragging = false; phone.classList.remove('drag'); });
  });
  phone.addEventListener('keydown', function (e) {
    var step = e.shiftKey ? 25 : 8, k = e.key;
    if (k === 'ArrowLeft') pos.x -= step; else if (k === 'ArrowRight') pos.x += step;
    else if (k === 'ArrowUp') pos.y -= step; else if (k === 'ArrowDown') pos.y += step; else return;
    e.preventDefault();
    pos.x = Math.max(16, Math.min(W - 16, pos.x)); pos.y = Math.max(28, Math.min(H - 28, pos.y));
    update();
  });
  accRange.addEventListener('input', update);
  fake.addEventListener('change', update);

  var saved = null;
  try { saved = localStorage.getItem('camshield-lang'); } catch (e) {}
  setLang(saved === 'ar' ? 'ar' : 'en');
})();
