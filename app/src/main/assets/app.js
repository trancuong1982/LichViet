(function () {
  var $ = function (id) { return document.getElementById(id); };
  var NB = window.AndroidBridge || null;
  var THU = ["Chủ nhật", "Thứ Hai", "Thứ Ba", "Thứ Tư", "Thứ Năm", "Thứ Sáu", "Thứ Bảy"];
  var THU_N = ["CN", "T2", "T3", "T4", "T5", "T6", "T7"];
  var THANG_AM = ["", "Giêng", "Hai", "Ba", "Tư", "Năm", "Sáu", "Bảy", "Tám", "Chín", "Mười", "Mười một", "Chạp"];
  var pad = function (n) { return (n < 10 ? "0" : "") + n; };
  var esc = function (s) { return String(s == null ? "" : s).replace(/[&<>"]/g, function (c) { return { "&": "&amp;", "<": "&lt;", ">": "&gt;", '"': "&quot;" }[c]; }); };

  /* ---------- Sáng / tối theo máy ---------- */
  window.setDark = function (d) { document.body.classList.toggle("dark", !!d); document.documentElement.className = d ? "dark-pre" : ""; };
  window.setDark(window.__dark);
  if (!NB && window.matchMedia) matchMedia("(prefers-color-scheme: dark)").addEventListener("change", function (e) { window.setDark(e.matches); });

  /* ---------- Ngày lễ ---------- */
  var LE_DUONG = {
    "1/1": "Tết Dương lịch", "9/1": "Ngày HS-SV Việt Nam", "3/2": "Thành lập Đảng CSVN", "14/2": "Lễ Tình nhân",
    "27/2": "Thầy thuốc Việt Nam", "8/3": "Quốc tế Phụ nữ", "26/3": "Thành lập Đoàn TNCS", "30/4": "Giải phóng miền Nam",
    "1/5": "Quốc tế Lao động", "19/5": "Sinh nhật Bác Hồ", "1/6": "Quốc tế Thiếu nhi", "21/6": "Báo chí Cách mạng Việt Nam", "28/6": "Gia đình Việt Nam",
    "27/7": "Thương binh Liệt sĩ", "19/8": "Cách mạng tháng Tám", "2/9": "Quốc khánh", "13/10": "Doanh nhân Việt Nam",
    "20/10": "Phụ nữ Việt Nam", "20/11": "Nhà giáo Việt Nam", "24/11": "Văn hóa Việt Nam", "22/12": "Thành lập QĐND Việt Nam", "25/12": "Giáng sinh"
  };
  var LE_AM = {
    "1/1": "Tết Nguyên đán", "2/1": "Tết Nguyên đán", "3/1": "Tết Nguyên đán", "15/1": "Tết Nguyên tiêu",
    "3/3": "Tết Hàn thực", "10/3": "Giỗ Tổ Hùng Vương", "15/4": "Lễ Phật đản", "5/5": "Tết Đoan ngọ",
    "7/7": "Thất tịch", "15/7": "Lễ Vu Lan", "15/8": "Tết Trung thu", "9/9": "Tết Trùng cửu",
    "15/10": "Tết Hạ nguyên", "23/12": "Ông Công ông Táo"
  };
  function holidays(d, m, y, L) {
    L = L || Lunar.solar2Lunar(d, m, y);
    var h = [];
    if (LE_DUONG[d + "/" + m]) h.push(LE_DUONG[d + "/" + m]);
    if (!L.leap && LE_AM[L.day + "/" + L.month]) h.push(LE_AM[L.day + "/" + L.month] + " (ÂL)");
    if (L.month === 12 && !L.leap && L.day >= 29) {           // Giao thừa: ngày cuối năm âm
      var n = new Date(y, m - 1, d + 1), Ln = Lunar.solar2Lunar(n.getDate(), n.getMonth() + 1, n.getFullYear());
      if (Ln.day === 1 && Ln.month === 1) h.push("Giao thừa");
    }
    return h;
  }
  function amText(L) { return L.day + "/" + L.month + (L.leap ? " nhuận" : ""); }
  function thangAm(L) { return "tháng " + THANG_AM[L.month] + (L.leap ? " (nhuận)" : ""); }

  /* ---------- Ngày sinh & tuổi ---------- */
  function getBirth() {
    try { return (NB ? NB.getBirth() : localStorage.getItem("birth")) || ""; } catch (e) { return ""; }
  }
  function setBirth(v) {
    try { if (NB) NB.setBirth(v); else localStorage.setItem("birth", v); } catch (e) {}
  }
  function tuoiInfo() {
    var b = getBirth(); if (!/^\d{4}-\d{2}-\d{2}$/.test(b)) return null;
    var p = b.split("-").map(Number), t = Lunar.tuoi(p[2], p[1], p[0]);
    t.birth = pad(p[2]) + "/" + pad(p[1]) + "/" + p[0];
    t.birthLunar = amText(t.lunar) + " năm " + t.canChi;
    return t;
  }
  function dots(n) { var s = '<span class="dots">'; for (var i = 1; i <= 5; i++) s += '<i class="' + (i <= n ? "f" : "") + '"></i>'; return s + "</span>"; }

  /* ---------- Đồng hồ & Hôm nay ---------- */
  var lastKey = "";
  function tick() {
    var n = new Date(), d = n.getDate(), m = n.getMonth() + 1, y = n.getFullYear();
    $("clock").textContent = pad(n.getHours()) + ":" + pad(n.getMinutes());
    var key = d + "/" + m + "/" + y + "/" + n.getHours();
    if (key === lastKey) return;
    lastKey = key;
    var L = Lunar.solar2Lunar(d, m, y);
    $("hWeek").textContent = THU[n.getDay()] + " · Tuần " + Lunar.isoWeek(d, m, y);
    $("hDate").textContent = d + " tháng " + m + ", " + y;
    $("gioCC").textContent = "Giờ " + Lunar.canChiHour(L.jd, n.getHours());
    $("lunarBig").innerHTML = L.day + "<small>/" + L.month + (L.leap ? "N" : "") + "</small>";
    $("lunarYear").textContent = "Năm " + Lunar.canChiYear(L.year);
    var hol = holidays(d, m, y, L);
    var rows = [
      ["Ngày", Lunar.canChiDay(L.jd) + " · tháng " + Lunar.canChiMonth(L.month, L.year)],
      ["Tiết khí", Lunar.tietKhi(L.jd)],
      ["Giờ hoàng đạo", Lunar.gioHoangDao(L.jd).map(function (g) { return g.split(" ")[0]; }).join(", ")]
    ];
    if (hol.length) rows.unshift(["Sự kiện", hol.join(", "), "hol"]);
    $("todayInfo").innerHTML = rows.map(function (r) { return '<div class="r"><span>' + r[0] + '</span><b class="' + (r[2] || "") + '">' + esc(r[1]) + "</b></div>"; }).join("");
    renderAgeCard();
    if (viewY === null) { viewY = y; viewM = m; selD = [d, m, y]; }
    renderCal();
  }

  function renderAgeCard() {
    var t = tuoiInfo(), n = new Date();
    if (!t) {
      $("ageCard").innerHTML = '<div class="age"><div class="av">?</div><div class="m"><b>Xem ngày tốt xấu theo tuổi</b><div class="s">Nhập ngày sinh một lần trong Cài đặt</div></div><button class="small">Nhập</button></div>';
      $("ageCard").onclick = function () { openTab("tab-set"); setTimeout(function () { $("birth").focus(); }, 200); };
      return;
    }
    var r = Lunar.danhGia(n.getDate(), n.getMonth() + 1, n.getFullYear(), t.chi);
    $("ageCard").innerHTML = '<div class="age"><div class="av">' + t.chiName + '</div><div class="m"><div class="s">Hôm nay với tuổi ' + t.canChi +
      '</div><b>' + r.muc + "</b> " + dots(r.diem) + '<div class="s">Giờ tốt: ' + r.gioTot.slice(0, 4).map(function (g) { return g.split(" ")[0]; }).join(", ") +
      '</div></div><span class="chip c' + r.diem + '">Chi tiết ›</span></div>';
    $("ageCard").onclick = openAge;
  }

  /* ---------- Lịch tháng ---------- */
  var viewY = null, viewM = null, selD = null;
  function renderCal() {
    var first = new Date(viewY, viewM - 1, 1), start = (first.getDay() + 6) % 7, t = new Date(), html = "";
    var last = new Date(viewY, viewM, 0).getDate();
    var La = Lunar.solar2Lunar(1, viewM, viewY), Lb = Lunar.solar2Lunar(last, viewM, viewY);
    $("calTitle").textContent = "Tháng " + viewM + ", " + viewY;
    var w1 = Lunar.isoWeek(1, viewM, viewY), w2 = Lunar.isoWeek(last, viewM, viewY);
    $("calSub").textContent = "Tuần " + w1 + " – " + w2 + " · ÂL " + (La.month === Lb.month ? thangAm(La) : "tháng " + THANG_AM[La.month] + " – " + THANG_AM[Lb.month]) + " " + Lunar.canChiYear(Lb.year);
    var tw = Lunar.isoWeek(t.getDate(), t.getMonth() + 1, t.getFullYear());
    for (var i = 0; i < 42; i++) {
      var dt = new Date(viewY, viewM - 1, 1 - start + i), d = dt.getDate(), m = dt.getMonth() + 1, y = dt.getFullYear();
      if (i % 7 === 0) {
        if (i >= 35 && m !== viewM) break;
        var wk = Lunar.isoWeek(d, m, y), cur = wk === tw && Math.abs(dt - t) < 7 * 864e5;
        html += '<div class="wk' + (cur ? " cur" : "") + '">' + wk + "</div>";
      }
      var L = Lunar.solar2Lunar(d, m, y), cls = "cell";
      if (i % 7 === 6) cls += " sun";
      if (m !== viewM) cls += " other";
      if (d === t.getDate() && m === t.getMonth() + 1 && y === t.getFullYear()) cls += " today";
      else if (selD && selD[0] === d && selD[1] === m && selD[2] === y) cls += " sel";
      if (holidays(d, m, y, L).length) cls += " dot";
      var lt = L.day === 1 ? L.day + "/" + L.month + (L.leap ? "N" : "") : L.day;
      html += '<div class="' + cls + '" data-d="' + d + "/" + m + "/" + y + '"><span class="s">' + d + '</span><span class="l' + (L.day === 1 || L.day === 15 ? " m" : "") + '">' + lt + "</span></div>";
    }
    $("calGrid").innerHTML = html;
    renderSel();
    renderEvents();
  }
  function renderSel() {
    if (!selD) return;
    var d = selD[0], m = selD[1], y = selD[2], dt = new Date(y, m - 1, d), L = Lunar.solar2Lunar(d, m, y), hol = holidays(d, m, y, L);
    $("selDay").innerHTML = '<div class="bx"><b>' + d + "</b><span>" + THU_N[dt.getDay()] + " · Tuần " + Lunar.isoWeek(d, m, y) + '</span></div><div class="tx"><b>Âm lịch ' +
      amText(L) + " " + Lunar.canChiYear(L.year) + "</b><br>Ngày " + Lunar.canChiDay(L.jd) + " · Tiết " + Lunar.tietKhi(L.jd) +
      "<br>Hoàng đạo: " + Lunar.gioHoangDao(L.jd).map(function (g) { return g.split(" ")[0]; }).join(", ") +
      (hol.length ? '<br><b class="hol">' + esc(hol.join(", ")) + "</b>" : "") + "</div>";
    renderDayEvents();
    var t = tuoiInfo();
    if (!t) { $("selAge").style.display = "none"; return; }
    var r = Lunar.danhGia(d, m, y, t.chi);
    $("selAge").style.display = "";
    $("selAge").innerHTML = '<div class="age"><div class="av">' + t.chiName + '</div><div class="m"><div class="s">Với tuổi ' + t.canChi + " · " + r.than +
      " · trực " + r.truc + "</div><b>" + r.muc + "</b> " + dots(r.diem) + '<div class="s">Giờ tốt: ' + r.gioTot.map(function (g) { return g.split(" ")[0]; }).join(", ") + "</div></div></div>";
  }
  function deviceEvents() {
    try { return NB && NB.getEvents ? JSON.parse(NB.getEvents(60)) : null; } catch (e) { return null; }
  }
  window.onCalendarChanged = function () { renderCal(); if ($("tab-set").classList.contains("active")) renderSettings(); };
  function renderEvents() {
    var dev = deviceEvents();
    if (dev) {
      var t0 = new Date(), html = dev.slice(0, 5).map(function (e) {
        var dt = new Date(e.y, e.m - 1, e.d), today = e.y === t0.getFullYear() && e.m === t0.getMonth() + 1 && e.d === t0.getDate();
        var col = e.kind === 1 ? "var(--red)" : e.kind === 2 ? "var(--orange)" : "var(--acc)";
        return '<div class="ev"><span><i style="display:inline-block;width:7px;height:7px;border-radius:4px;background:' + col + ';margin-right:8px"></i>' +
          (e.kind === 1 ? '<span class="hol" style="color:var(--red)!important">' + esc(e.title) + "</span>" : esc(e.title)) + "</span><b>" +
          (today ? "Hôm nay" : THU_N[dt.getDay()] + " · " + pad(e.d) + "/" + pad(e.m)) + (e.time ? " " + e.time : "") + "</b></div>";
      }).join("");
      $("events").innerHTML = html || '<div class="muted">Không có sự kiện.</div>';
      return;
    }
    var out = [], t = new Date(); t.setHours(0, 0, 0, 0);
    for (var k = 1; k <= 120 && out.length < 4; k++) {
      var dt = new Date(t.getTime() + k * 864e5), d = dt.getDate(), m = dt.getMonth() + 1, y = dt.getFullYear();
      var L = Lunar.solar2Lunar(d, m, y), h = holidays(d, m, y, L);
      if (L.day === 1 && !h.length) h = ["Mùng 1 " + thangAm(L)];
      if (L.day === 15 && !h.length) h = ["Rằm " + thangAm(L)];
      h.forEach(function (x) { if (out.length < 4) out.push('<div class="ev"><span>' + esc(x) + "</span><b>" + THU_N[dt.getDay()] + " · " + pad(d) + "/" + pad(m) + "</b></div>"); });
    }
    $("events").innerHTML = out.join("");
  }
  $("calGrid").addEventListener("click", function (e) {
    var c = e.target.closest(".cell"); if (!c) return;
    var p = c.getAttribute("data-d").split("/").map(Number);
    selD = p; if (p[1] !== viewM) { viewM = p[1]; viewY = p[2]; }
    renderCal();
  });
  function shiftM(k) { viewM += k; if (viewM < 1) { viewM = 12; viewY--; } if (viewM > 12) { viewM = 1; viewY++; } renderCal(); }
  $("prevM").onclick = function () { shiftM(-1); };
  $("nextM").onclick = function () { shiftM(1); };
  $("btnToday").onclick = function () { var t = new Date(); viewY = t.getFullYear(); viewM = t.getMonth() + 1; selD = [t.getDate(), viewM, viewY]; renderCal(); };
  var sx = null;
  $("calGrid").addEventListener("touchstart", function (e) { sx = e.touches[0].clientX; }, { passive: true });
  $("calGrid").addEventListener("touchend", function (e) {
    if (sx === null) return; var dx = e.changedTouches[0].clientX - sx; sx = null;
    if (Math.abs(dx) > 60) shiftM(dx < 0 ? 1 : -1);
  });

  /* ---------- Màn xem ngày theo tuổi ---------- */
  function openAge() {
    var t = tuoiInfo(); if (!t) return;
    var n = new Date(), r = Lunar.danhGia(n.getDate(), n.getMonth() + 1, n.getFullYear(), t.chi);
    $("ageProfile").innerHTML = '<div class="av">' + t.chiName + '</div><div class="m"><div class="s">Ngày sinh ' + t.birth + " · ÂL " + t.birthLunar +
      "</div><b>Tuổi " + t.canChi + '</b><div class="s">Mệnh ' + t.menh + '</div></div><button class="small" id="ageEdit">Sửa</button>';
    $("ageEdit").onclick = function () { closeAge(); openTab("tab-set"); };
    var L = r.L;
    $("ageHero").innerHTML = '<div class="s">Hôm nay · ' + THU_N[n.getDay()] + " " + pad(n.getDate()) + "/" + pad(n.getMonth() + 1) + " · ÂL " + amText(L) +
      " · ngày " + r.canChiNgay + '</div><div class="m"><b>' + r.muc + "</b>" + dots(r.diem) + '</div><div class="g">Giờ tốt cho bạn: ' + r.gioTot.join(", ") + "</div>";
    $("ageWhy").innerHTML = r.lyDo.map(function (x) {
      return '<div class="why"><span class="k ' + (x.ok > 0 ? "p" : x.ok < 0 ? "n" : "z") + '">' + (x.ok > 0 ? "✓" : x.ok < 0 ? "✕" : "–") + "</span><div><b>" + esc(x.t) + "</b><small>" + esc(x.n) + "</small></div></div>";
    }).join("");
    $("ageUpTitle").textContent = "14 NGÀY TỚI CHO TUỔI " + t.canChi.toUpperCase();
    var up = "";
    for (var k = 1; k <= 14; k++) {
      var dt = new Date(n.getFullYear(), n.getMonth(), n.getDate() + k), d = dt.getDate(), m = dt.getMonth() + 1, y = dt.getFullYear();
      var e = Lunar.danhGia(d, m, y, t.chi), why = e.xung ? "Xung tuổi " + t.chiName : (e.hoangDao ? "Hoàng đạo " : "Hắc đạo ") + e.than + " · trực " + e.truc;
      up += '<div class="up"><div class="d">' + THU_N[dt.getDay()] + " · " + pad(d) + "/" + pad(m) + "<small>" + amText(e.L) + " · " + e.canChiNgay +
        '</small></div><div class="w">' + why + '</div><span class="chip c' + e.diem + '">' + e.muc + "</span></div>";
    }
    $("ageUp").innerHTML = up;
    $("scrAge").classList.add("show"); $("scrAge").scrollTop = 0;
    history.pushState({ age: 1 }, "");
  }
  function closeAge() { $("scrAge").classList.remove("show"); }
  $("ageBack").onclick = function () { history.back(); };
  window.addEventListener("popstate", function () { closeAge(); $("scrEv").classList.remove("show"); });


  /* ---------- Sự kiện trong ngày + Thêm / sửa sự kiện (ghi vào lịch máy) ---------- */
  var THU_F = ["Chủ nhật", "Thứ Hai", "Thứ Ba", "Thứ Tư", "Thứ Năm", "Thứ Sáu", "Thứ Bảy"];
  function canWrite() { try { return NB && NB.canWriteCalendar(); } catch (e) { return false; } }
  function renderDayEvents() {
    if (!selD) return;
    var d = selD[0], m = selD[1], y = selD[2], L = Lunar.solar2Lunar(d, m, y), rows = [];
    $("dayEvTitle").textContent = "SỰ KIỆN " + pad(d) + "/" + pad(m);
    holidays(d, m, y, L).forEach(function (h) {
      var off = OFF_DAYS(d, m, L);
      rows.push('<div class="evi"><i style="background:var(--red)"></i><div class="t"><b style="color:var(--red)">' + esc(h.replace(" (ÂL)", "")) + (off ? '<span class="tag off">Nghỉ</span>' : "") + "</b><span>Ngày lễ Việt Nam</span></div></div>");
    });
    if (!holidays(d, m, y, L).length && (L.day === 1 || L.day === 15))
      rows.push('<div class="evi"><i style="background:var(--orange)"></i><div class="t"><b style="color:var(--orange)">' + (L.day === 1 ? "Mùng 1" : "Rằm") + " tháng " + L.month + ' ÂL</b><span>Âm lịch</span></div></div>');
    var dev = []; try { dev = NB && NB.dayEvents ? JSON.parse(NB.dayEvents(y, m, d)) : []; } catch (e) {}
    dayCache = dev;
    dev.forEach(function (e, i) {
      var rep = { weekly: " · hằng tuần", monthly: " · hằng tháng", yearly: " · hằng năm", lunar: " · hằng năm (âm)" }[e.repeat] || "";
      rows.push('<div class="evi"><i style="background:' + (e.holiday ? "var(--red)" : e.color) + '"></i><div class="t"><b>' + esc(e.title) + "</b><span>" +
        (e.allDay ? "Cả ngày" : e.time + (e.end ? " – " + e.end : "")) + rep + " · " + esc(e.calName) + "</span></div>" +
        (e.editable && !e.holiday ? '<button data-i="' + i + '">Sửa</button>' : "") + "</div>");
    });
    $("dayEv").innerHTML = rows.join("") || '<div class="muted">Chưa có sự kiện. Chạm “＋ Thêm sự kiện” hoặc giữ lâu một ngày trên lịch.</div>';
    $("dayEv").querySelectorAll("button[data-i]").forEach(function (b) { b.onclick = function () { openEvForm(dayCache[parseInt(b.getAttribute("data-i"), 10)]); }; });
  }
  var dayCache = [];
  function OFF_DAYS(d, m, L) {
    var k = d + "/" + m, a = L.day + "/" + L.month;
    var gt = false;
    if (L.month === 12 && !L.leap && L.day >= 29) { var n = new Date(selD[2], m - 1, d + 1), Ln = Lunar.solar2Lunar(n.getDate(), n.getMonth() + 1, n.getFullYear()); gt = Ln.day === 1 && Ln.month === 1; }
    return gt || k === "1/1" || k === "30/4" || k === "1/5" || k === "2/9" || (!L.leap && (a === "1/1" || a === "2/1" || a === "3/1" || a === "10/3"));
  }
  var ev = { edit: null, dtype: "s", date: null };
  function fillSel(id, from, to, label) { var h = ""; for (var i = from; i <= to; i++) h += '<option value="' + i + '">' + (label ? label(i) : i) + "</option>"; $(id).innerHTML = h; }
  fillSel("evLd", 1, 30, function (i) { return "Ngày " + i; });
  fillSel("evLm", 1, 12, function (i) { return "Tháng " + (i === 1 ? "Giêng" : i === 12 ? "Chạp" : i); });
  function remindOpts() {
    var o = $("evAllDay").checked ? [[-1, "Không nhắc"], [0, "0h đầu ngày"], [240, "20h tối hôm trước"], [1440, "Trước 1 ngày"]]
      : [[-1, "Không nhắc"], [0, "Đúng giờ"], [15, "Trước 15 phút"], [30, "Trước 30 phút"], [60, "Trước 1 giờ"], [1440, "Trước 1 ngày"]];
    var cur = $("evRemind").value;
    $("evRemind").innerHTML = o.map(function (x) { return '<option value="' + x[0] + '">' + x[1] + "</option>"; }).join("");
    if (o.some(function (x) { return String(x[0]) === cur; })) $("evRemind").value = cur; else $("evRemind").value = $("evAllDay").checked ? "240" : "15";
  }
  function setDType(t) {
    ev.dtype = t;
    $("evDType").querySelectorAll("button").forEach(function (b) { b.classList.toggle("on", b.getAttribute("data-v") === t); });
    $("evSolarBox").style.display = t === "s" ? "" : "none";
    $("evLunarBox").style.display = t === "l" ? "" : "none";
    if (t === "l" && $("evDate").value) {          // đổi dương → âm cho đúng ngày đang chọn
      var p = $("evDate").value.split("-").map(Number), L = Lunar.solar2Lunar(p[2], p[1], p[0]);
      $("evLd").value = L.day; $("evLm").value = L.month; $("evLy").value = L.year; $("evLeap").checked = !!L.leap;
    }
    conv();
  }
  function solarOf() {
    if (ev.dtype === "s") { if (!$("evDate").value) return null; var p = $("evDate").value.split("-").map(Number); return [p[0], p[1], p[2]]; }
    var r = ""; try { r = NB ? NB.lunarToSolar(+$("evLd").value, +$("evLm").value, +$("evLy").value, $("evLeap").checked) : ""; } catch (e) {}
    if (!r) return null; var q = r.split("-").map(Number); return q;
  }
  function conv() {
    var s = solarOf();
    if (!s) { $("evConv").textContent = ev.dtype === "l" ? "Năm này không có tháng nhuận đó." : ""; return; }
    var dt = new Date(s[0], s[1] - 1, s[2]), L = Lunar.solar2Lunar(s[2], s[1], s[0]);
    $("evConv").innerHTML = ev.dtype === "l" ? "→ Dương lịch: <b>" + THU_F[dt.getDay()] + ", " + pad(s[2]) + "/" + pad(s[1]) + "/" + s[0] + "</b>"
      : "→ Âm lịch: <b>" + L.day + "/" + L.month + (L.leap ? " nhuận" : "") + " · " + Lunar.canChiYear(L.year) + "</b> · " + THU_F[dt.getDay()];
  }
  function loadCals(sel) {
    var cals = []; try { cals = JSON.parse(NB.listCalendars()); } catch (e) {}
    var w = cals.filter(function (c) { return c.writable && !c.lunar && !c.holiday; });
    $("evCal").innerHTML = w.map(function (c) { return '<option value="' + c.id + '">' + esc(c.name) + (c.account && c.account !== c.name ? " · " + esc(c.account) : "") + "</option>"; }).join("");
    var pick = sel != null ? sel : (w.filter(function (c) { return c.primary; })[0] || w[0] || {}).id;
    if (pick != null) $("evCal").value = pick;
    return w.length;
  }
  function openEvForm(e) {
    if (!NB) { toast("Chỉ dùng được trong ứng dụng trên điện thoại"); return; }
    if (!canWrite()) { NB.requestCalendar(); toast("Cho phép Lịch Việt đọc & ghi lịch để thêm sự kiện"); return; }
    ev.edit = e || null;
    var d = selD || [new Date().getDate(), new Date().getMonth() + 1, new Date().getFullYear()];
    $("evTitleBar").textContent = e ? "Sửa sự kiện" : "Thêm sự kiện";
    $("evName").value = e ? e.title : ""; $("evNote").value = e ? e.note || "" : "";
    $("evDate").value = d[2] + "-" + pad(d[1]) + "-" + pad(d[0]);
    $("evAllDay").checked = e ? e.allDay : true;
    $("evStart").value = e && e.time ? e.time : "08:00"; $("evEnd").value = e && e.end ? e.end : "09:00";
    $("evTimes").style.display = $("evAllDay").checked ? "none" : "";
    $("evRepeat").value = e ? e.repeat : "none";
    $("evRemind").value = ""; remindOpts();
    if (!loadCals(e ? e.cal : null)) { toast("Không tìm thấy lịch có thể ghi trên máy"); return; }
    setDType(e && e.repeat === "lunar" ? "l" : "s");
    $("evDel").style.display = e ? "" : "none"; $("evDel").textContent = "Xoá sự kiện"; $("evDel").dataset.arm = "";
    $("scrEv").classList.add("show"); $("scrEv").scrollTop = 0;
    history.pushState({ ev: 1 }, "");
    if (!e) setTimeout(function () { $("evName").focus(); }, 250);
  }
  $("evDType").querySelectorAll("button").forEach(function (b) { b.onclick = function () { setDType(b.getAttribute("data-v")); }; });
  ["evDate", "evLd", "evLm", "evLy", "evLeap"].forEach(function (id) { $(id).addEventListener("change", conv); $(id).addEventListener("input", conv); });
  $("evAllDay").onchange = function () { $("evTimes").style.display = this.checked ? "none" : ""; remindOpts(); };
  $("evBack").onclick = function () { history.back(); };
  $("btnAddEv").onclick = function () { openEvForm(null); };
  $("evSave").onclick = function () {
    var title = $("evName").value.trim();
    if (!title) { toast("Nhập tiêu đề sự kiện"); $("evName").focus(); return; }
    var s = solarOf(); if (!s) { toast("Ngày âm lịch không hợp lệ"); return; }
    var rep = $("evRepeat").value, j = { title: title, note: $("evNote").value.trim(), y: s[0], m: s[1], d: s[2], allDay: $("evAllDay").checked,
      start: $("evStart").value, end: $("evEnd").value, repeat: rep, remind: parseInt($("evRemind").value, 10), cal: parseInt($("evCal").value, 10) };
    if (!j.allDay && j.end && j.end <= j.start) { toast("Giờ kết thúc phải sau giờ bắt đầu"); return; }
    if (rep === "lunar") { var L = Lunar.solar2Lunar(s[2], s[1], s[0]); j.lunar = ev.dtype === "l" ? { d: +$("evLd").value, m: +$("evLm").value, leap: false } : { d: L.day, m: L.month, leap: false }; }
    var r = {}; try { r = JSON.parse(NB.saveEvent(JSON.stringify(j), ev.edit ? String(ev.edit.id) : "")); } catch (e) { r = { ok: false, err: "Lỗi" }; }
    if (!r.ok) { toast(r.err || "Không lưu được"); return; }
    toast(rep === "lunar" ? "Đã lưu – tạo sẵn " + r.count + " năm theo âm lịch" : "Đã lưu vào lịch");
    selD = [s[2], s[1], s[0]]; viewY = s[0]; viewM = s[1];
    history.back(); setTimeout(renderCal, 50);
  };
  $("evDel").onclick = function () {
    if (!ev.edit) return;
    if (!this.dataset.arm) { this.dataset.arm = "1"; this.textContent = ev.edit.repeat === "lunar" ? "Chạm lần nữa để xoá (cả các năm)" : "Chạm lần nữa để xoá"; return; }
    var ok = false; try { ok = NB.deleteEvent(String(ev.edit.id)); } catch (e) {}
    toast(ok ? "Đã xoá sự kiện" : "Không xoá được");
    history.back(); setTimeout(renderCal, 50);
  };
  // Giữ lâu 1 ngày trên lịch → thêm sự kiện ngày đó
  (function () {
    var timer = null;
    $("calGrid").addEventListener("touchstart", function (e) {
      var c = e.target.closest(".cell"); if (!c) return;
      timer = setTimeout(function () { var p = c.getAttribute("data-d").split("/").map(Number); selD = p; renderCal(); openEvForm(null); }, 550);
    }, { passive: true });
    ["touchend", "touchmove", "touchcancel"].forEach(function (t) { $("calGrid").addEventListener(t, function () { clearTimeout(timer); }, { passive: true }); });
  })();

  /* ---------- Tab ---------- */

  /* ---------- Đếm ngược (danh sách riêng trong app) ---------- */
  var CD_T = {
    bd: { n: "Sinh nhật", c: "#FF7AA2", svg: '<path fill="#FF7AA2" d="M7 11h10a2 2 0 0 1 2 2v7H5v-7a2 2 0 0 1 2-2z"/><path fill="#fff" fill-opacity=".75" d="M5 14h14v2H5z"/><path fill="#FFE08A" d="M11 6h2v5h-2z"/><path fill="#FF9800" d="M12 2.5c1.6 1.6 1.2 3 0 3.6-1.2-.6-1.6-2 0-3.6z"/>' },
    gio: { n: "Ngày giỗ", c: "#B39DDB", svg: '<path fill="#B39DDB" d="M7 13h10v6.5a1.5 1.5 0 0 1-1.5 1.5h-7A1.5 1.5 0 0 1 7 19.5z"/><path stroke="#9C88C9" stroke-width="1.4" d="M9 13V5.5M12 13V4.5M15 13V5.5"/><circle cx="9" cy="4.5" r="1" fill="#FF7043"/><circle cx="12" cy="3.5" r="1" fill="#FF7043"/><circle cx="15" cy="4.5" r="1" fill="#FF7043"/>' },
    love: { n: "Kỷ niệm", c: "#FF5C6C", svg: '<path fill="#FF5C6C" d="M12 20C3 13 4 6 8.5 6c2 0 3 1.5 3.5 2.5.5-1 1.5-2.5 3.5-2.5C20 6 21 13 12 20z"/>' },
    other: { n: "Khác", c: "#FFC107", svg: '<path fill="#FFC107" d="M12 3l2.6 5.4 5.9.8-4.3 4.1 1 5.9L12 16.4l-5.2 2.8 1-5.9-4.3-4.1 5.9-.8z"/>' }
  };
  var THU7 = ["Chủ Nhật", "Thứ Hai", "Thứ Ba", "Thứ Tư", "Thứ Năm", "Thứ Sáu", "Thứ Bảy"];
  function cdIcon(t, bg) { var x = CD_T[t] || CD_T.other; return '<span class="cdic" style="background:' + x.c + '26"><svg viewBox="0 0 24 24">' + x.svg + "</svg></span>"; }
  var cdFilter = "all", cdData = [];
  function cdLoad() { try { cdData = NB && NB.cdList ? JSON.parse(NB.cdList()) : JSON.parse(localStorage.getItem("cdMock") || "[]"); } catch (e) { cdData = []; } }
  function cdDaysTxt(e) { return e.days === 0 ? "Hôm nay" : e.days === 1 ? "Ngày mai" : String(e.days); }
  function renderCd() {
    cdLoad();
    var t = new Date(), L = Lunar.solar2Lunar(t.getDate(), t.getMonth() + 1, t.getFullYear());
    $("cdToday").textContent = "Hôm nay: " + THU7[t.getDay()] + " " + t.getDate() + "/" + (t.getMonth() + 1) + " · ÂL " + L.day + "/" + L.month;
    var F = [["all", "Tất cả"], ["bd", "Sinh nhật"], ["gio", "Ngày giỗ"], ["love", "Kỷ niệm"], ["other", "Khác"]];
    $("cdFilter").innerHTML = F.map(function (f) { return '<button class="chp' + (f[0] === cdFilter ? " on" : "") + '" data-v="' + f[0] + '">' + f[1] + "</button>"; }).join("");
    $("cdFilter").querySelectorAll("button").forEach(function (b) { b.onclick = function () { cdFilter = b.getAttribute("data-v"); renderCd(); }; });
    var list = cdData.filter(function (e) { return cdFilter === "all" || e.type === cdFilter; });
    var up = list.filter(function (e) { return !e.past; }), past = list.filter(function (e) { return e.past; });
    var row = function (e) {
      var cal = e.lunar ? "ÂL" : "DL", col = e.lunar ? "#B36B00" : "var(--acc)";
      var sub = '<i style="color:' + col + '">' + cal + " " + e.d + "/" + e.m + (!e.yearly && e.y ? "/" + e.y : "") + "</i>" +
        (e.past ? " · đã qua " + (-e.days) + " ngày" : " · " + THU7[e.wd] + " " + pad(e.sd) + "/" + pad(e.sm) + (e.note ? " · " + e.note : ""));
      var num = e.past ? "" : '<div class="n"><b class="' + (e.days <= 7 ? "hot" : "") + '"' + (e.days <= 1 ? ' style="font-size:15px"' : "") + ">" + cdDaysTxt(e) + "</b>" + (e.days > 1 ? "<small>ngày</small>" : "") + "</div>";
      return '<div class="cdrow' + (e.past ? " past" : "") + '" data-id="' + e.id + '">' + cdIcon(e.type) + '<div class="t"><b>' + esc(e.name) + "</b><small>" + sub + "</small></div>" + num + "</div>";
    };
    $("cdList").innerHTML = up.length ? up.map(row).join("") : '<div class="muted" style="padding:14px 0;text-align:center">Chưa có sự kiện. Bấm <b>+</b> để thêm sinh nhật, ngày giỗ, kỷ niệm…</div>';
    $("cdPastBox").classList.toggle("hide", !past.length);
    $("cdPast").innerHTML = past.map(row).join("");
    document.querySelectorAll("#tab-cd .cdrow").forEach(function (r) { r.onclick = function () { openCdForm(cdData.filter(function (e) { return e.id === r.getAttribute("data-id"); })[0]); }; });
  }
  var cdCur = null;
  function cdSeg(id, v) { $(id).querySelectorAll("button").forEach(function (b) { b.classList.toggle("on", b.getAttribute("data-v") === v); }); }
  function cdSegVal(id) { var b = $(id).querySelector("button.on"); return b ? b.getAttribute("data-v") : ""; }
  function cdFillDays() {
    var lunar = cdSegVal("cdCal") === "l", keep = +$("cdD").value || 1, max = lunar ? 30 : 31;
    $("cdD").innerHTML = Array.from({ length: max }, function (_, i) { return "<option>" + (i + 1) + "</option>"; }).join("");
    $("cdD").value = Math.min(keep, max);
    var km = +$("cdM").value || 1;
    $("cdM").innerHTML = Array.from({ length: 12 }, function (_, i) { return '<option value="' + (i + 1) + '">' + (lunar ? (i === 0 ? "Giêng" : i === 11 ? "Chạp" : i + 1) : i + 1) + "</option>"; }).join("");
    $("cdM").value = km;
    $("cdYLab").firstChild.textContent = cdSegVal("cdRep") === "o" ? "Năm" : cdSegVal("cdType") === "gio" ? "Năm mất" : "Năm gốc";
    $("cdY").placeholder = cdSegVal("cdRep") === "o" ? "Bắt buộc" : "Không bắt buộc";
  }
  function cdForm() {
    return { id: cdCur ? cdCur.id : "", name: $("cdName").value.trim(), type: cdSegVal("cdType") || "bd", lunar: cdSegVal("cdCal") === "l",
      yearly: cdSegVal("cdRep") === "y", noti: $("cdNoti").checked, d: +$("cdD").value, m: +$("cdM").value, y: +$("cdY").value || 0 };
  }
  function cdPreview() {
    var f = cdForm();
    if (!f.yearly && !f.y) { $("cdPrev").innerHTML = '<span class="muted">Nhập năm diễn ra cho sự kiện một lần.</span>'; return; }
    var r = {}; try { r = NB && NB.cdPreview ? JSON.parse(NB.cdPreview(JSON.stringify(f))) : {}; } catch (e) {}
    if (!r.sy) { $("cdPrev").innerHTML = '<span class="muted">Ngày không hợp lệ.</span>'; return; }
    var lun = f.lunar ? " (ÂL " + f.d + "/" + f.m + ")" : "";
    $("cdPrev").innerHTML = r.past ? "Đã qua: <b>" + THU7[r.wd] + " " + r.sd + "/" + r.sm + "/" + r.sy + "</b>" + lun + " · " + (-r.days) + " ngày trước"
      : "Lần tới: <b>" + THU7[r.wd] + " " + r.sd + "/" + r.sm + "/" + r.sy + "</b>" + lun + '<br>Còn <b style="color:#E5261E">' + (r.days === 0 ? "hôm nay" : r.days + " ngày") + "</b>" + (r.note ? " · " + r.note : "");
  }
  function openCdForm(e) {
    cdCur = e || null;
    $("cdTitleBar").textContent = e ? "Sửa ngày đếm ngược" : "Thêm ngày đếm ngược";
    $("cdType").innerHTML = ["bd", "gio", "love", "other"].map(function (k) { return '<button data-v="' + k + '">' + cdIcon(k) + CD_T[k].n + "</button>"; }).join("");
    $("cdType").querySelectorAll("button").forEach(function (b) { b.onclick = function () { cdSeg("cdType", b.getAttribute("data-v")); cdFillDays(); }; });
    cdSeg("cdType", e ? e.type : "bd"); cdSeg("cdCal", e ? (e.lunar ? "l" : "s") : "l"); cdSeg("cdRep", e ? (e.yearly ? "y" : "o") : "y");
    $("cdName").value = e ? e.name : ""; $("cdNoti").checked = e ? e.noti : true; $("cdY").value = e && e.y ? e.y : "";
    $("cdD").value = ""; $("cdM").value = "";
    cdFillDays(); $("cdD").value = e ? e.d : 1; $("cdM").value = e ? e.m : 1; cdPreview();
    $("cdDel").style.display = e ? "" : "none"; $("cdDel").textContent = "Xoá sự kiện"; $("cdDel").dataset.arm = "";
    $("scrCd").classList.add("show"); $("scrCd").scrollTop = 0;
    history.pushState({ cd: 1 }, "");
    if (!e) setTimeout(function () { $("cdName").focus(); }, 250);
  }
  ["cdCal", "cdRep"].forEach(function (id) { $(id).querySelectorAll("button").forEach(function (b) { b.onclick = function () { cdSeg(id, b.getAttribute("data-v")); cdFillDays(); cdPreview(); }; }); });
  ["cdD", "cdM", "cdY"].forEach(function (id) { $(id).addEventListener("input", cdPreview); $(id).addEventListener("change", cdPreview); });
  $("cdBack").onclick = function () { history.back(); };
  $("cdAdd").onclick = function () { openCdForm(null); };
  $("cdSave").onclick = function () {
    var f = cdForm();
    if (!f.name) { toast("Nhập tên sự kiện"); $("cdName").focus(); return; }
    if (!f.yearly && !f.y) { toast("Sự kiện một lần cần nhập năm"); return; }
    if (NB && NB.cdSave) NB.cdSave(JSON.stringify(f));
    toast("Đã lưu: " + f.name); history.back(); renderCd();
  };
  $("cdDel").onclick = function () {
    var b = $("cdDel");
    if (!b.dataset.arm) { b.dataset.arm = "1"; b.textContent = "Chạm lần nữa để xoá"; return; }
    if (NB && NB.cdDelete && cdCur) NB.cdDelete(cdCur.id);
    toast("Đã xoá"); history.back(); renderCd();
  };
  window.addEventListener("popstate", function () { $("scrCd").classList.remove("show"); });
  window.__openCd = function () { $("scrCd").classList.remove("show"); openTab("tab-cd"); };
  function openTab(id) {
    document.querySelectorAll("nav.bottom button").forEach(function (x) { x.classList.toggle("active", x.getAttribute("data-tab") === id); });
    document.querySelectorAll(".tab").forEach(function (x) { x.classList.toggle("active", x.id === id); });
    if (id === "tab-set") renderSettings();
    if (id === "tab-cd") renderCd();
    window.scrollTo(0, 0);
  }
  document.querySelectorAll("nav.bottom button").forEach(function (b) { b.onclick = function () { openTab(b.getAttribute("data-tab")); }; });
  try { if (NB && NB.takeOpen && NB.takeOpen() === "cd") openTab("tab-cd"); } catch (e) {}

  /* ---------- Thời tiết ---------- */
  function icon(code, isDay, cls) { return '<div class="ic ' + (cls || "") + '">' + WX.icon(code, isDay) + "</div>"; }
  function currentModel() { try { return NB ? NB.getModel() : (localStorage.getItem("model") || "ecmwf_ifs"); } catch (e) { return "ecmwf_ifs"; } }

  function renderWeather(w, placeName, ts) {
    var c = w.current, dly = w.daily, h = w.hourly, num = WX.num;
    var place = placeName || "Vị trí hiện tại", t = new Date(ts), hint = WX.rainHint(w);
    $("place").textContent = place; $("place2").textContent = place;
    $("upd").textContent = "Cập nhật " + pad(t.getHours()) + ":" + pad(t.getMinutes());
    $("wIcon").innerHTML = WX.icon(c.weather_code, c.is_day);
    $("wTemp").textContent = Math.round(c.temperature_2m) + "°";
    $("wDesc").textContent = WX.desc(c.weather_code) + " · cảm giác " + Math.round(c.apparent_temperature) + "°";
    $("wHL").innerHTML = "Cao " + Math.round(dly.temperature_2m_max[0]) + "°<br>Thấp " + Math.round(dly.temperature_2m_min[0]) + "°<br>Ẩm " + c.relative_humidity_2m + "%";
    var hintHtml = hint ? '<div class="ic">' + (WX_ICONS.umbrella || "") + "</div><span>" + esc(hint) + "</span>" : "";
    $("hint1").innerHTML = hintHtml; $("hint2").innerHTML = hintHtml;

    var i0 = WX.hourIndex(w), five = "", firstRain = -1;
    for (var i = i0 + 1; i < Math.min(i0 + 6, h.time.length); i++) {
      var pr = h.precipitation_probability ? h.precipitation_probability[i] : null;
      var rainy = h.weather_code[i] >= 51 || (pr != null && pr >= 50);
      if (rainy && firstRain < 0) firstRain = i;
      five += '<div class="' + (i === firstRain ? "on" : "") + '">' + WX.hourOf(h.time[i]) + "h" + icon(h.weather_code[i], h.is_day[i]) +
        "<b>" + Math.round(h.temperature_2m[i]) + '°</b><div class="p">' + WX.popText(h, i) + "</div></div>";
    }
    $("hours5").innerHTML = five;

    $("hIcon").innerHTML = WX.icon(c.weather_code, c.is_day);
    $("hTemp").textContent = Math.round(c.temperature_2m) + "°";
    $("hDesc").textContent = WX.desc(c.weather_code) + " · cảm giác " + Math.round(c.apparent_temperature) + "°";
    var uv = dly.uv_index_max && dly.uv_index_max[0] != null ? Math.round(dly.uv_index_max[0]) : null;
    var uvT = uv == null ? "–" : uv + (uv >= 8 ? " · rất cao" : uv >= 6 ? " · cao" : uv >= 3 ? " · TB" : " · thấp");
    $("hMet").innerHTML = "<div>Ẩm<b>" + c.relative_humidity_2m + "%</b></div><div>Gió<b>" + Math.round(c.wind_speed_10m) + " km/h</b></div><div>UV<b>" + uvT +
      "</b></div><div>Lặn<b>" + (dly.sunset[0] || "").slice(11) + "</b></div>";

    var hh = "";
    for (var j = i0; j < Math.min(i0 + 24, h.time.length); j++) {
      hh += "<div>" + (j === i0 ? "Giờ này" : WX.hourOf(h.time[j]) + "h") + icon(h.weather_code[j], h.is_day[j]) + "<b>" + Math.round(h.temperature_2m[j]) +
        '°</b><div class="p">' + WX.popText(h, j) + "</div></div>";
    }
    $("h24").innerHTML = hh;

    var lo = Math.min.apply(null, dly.temperature_2m_min), hi = Math.max.apply(null, dly.temperature_2m_max), span = Math.max(1, hi - lo), dd = "";
    for (var k = 0; k < dly.time.length; k++) {
      var p = dly.time[k].split("-").map(Number), dt = new Date(p[0], p[1] - 1, p[2]), L = Lunar.solar2Lunar(p[2], p[1], p[0]);
      var mn = dly.temperature_2m_min[k], mx = dly.temperature_2m_max[k];
      var pp = dly.precipitation_probability_max ? dly.precipitation_probability_max[k] : null;
      var ppT = pp != null ? pp + "%" : (num(dly.precipitation_sum[k], 0) >= 0.1 ? num(dly.precipitation_sum[k], 0).toFixed(1) + "mm" : "");
      dd += '<div class="d7"><div class="n"><b>' + (k === 0 ? "Hôm nay" : THU[dt.getDay()]) + "</b><div>" + pad(p[2]) + "/" + pad(p[1]) + " · ÂL " + L.day + "/" + L.month +
        "</div></div>" + icon(dly.weather_code[k], 1) + '<span class="pp">' + ppT + '</span><div class="bar"><span class="lo">' + Math.round(mn) +
        '°</span><span class="tr"><i style="left:' + ((mn - lo) / span * 100).toFixed(0) + "%;right:" + ((hi - mx) / span * 100).toFixed(0) + '%"></i></span><b>' + Math.round(mx) + "°</b></div></div>";
    }
    $("d7").innerHTML = dd;
    var mdl = (WX.MODELS.filter(function (x) { return x.id === currentModel(); })[0] || {}).name || "";
    $("src").textContent = "Nguồn: Open-Meteo · " + mdl;
  }

  function setSpin(on) { document.querySelectorAll(".btnRefresh").forEach(function (b) { b.classList.toggle("spin", on); }); }
  window.onNativeWeather = function (payload, err) {
    setSpin(false);
    if (payload) { try { var o = JSON.parse(payload); renderWeather(o.w, o.place, o.ts); } catch (e) {} }
    if (err) toast(err);
  };
  function toast(msg) {
    var t = $("toast"); t.textContent = msg; t.classList.add("show");
    clearTimeout(toast._t); toast._t = setTimeout(function () { t.classList.remove("show"); }, 3500);
  }
  function webRefresh() {
    if (!navigator.geolocation) return;
    navigator.geolocation.getCurrentPosition(function (p) {
      var lat = p.coords.latitude.toFixed(4), lon = p.coords.longitude.toFixed(4);
      Promise.all([
        fetch(WX.url(lat, lon, currentModel())).then(function (r) { return r.json(); }),
        fetch("https://api.bigdatacloud.net/data/reverse-geocode-client?latitude=" + lat + "&longitude=" + lon + "&localityLanguage=vi")
          .then(function (r) { return r.json(); }).catch(function () { return null; })
      ]).then(function (res) {
        var g = res[1], name = g ? [g.locality || g.city, g.principalSubdivision].filter(Boolean).join(", ") : "";
        var o = { w: res[0], place: name, ts: Date.now() };
        try { localStorage.setItem("wcache", JSON.stringify(o)); } catch (e) {}
        window.onNativeWeather(JSON.stringify(o), null);
      }).catch(function () { window.onNativeWeather("", "Không tải được thời tiết"); });
    }, function () { window.onNativeWeather("", "Chưa có quyền vị trí"); }, { timeout: 15000, maximumAge: 600000 });
  }
  function refresh() { setSpin(true); if (NB) NB.requestWeather(); else webRefresh(); }
  try { var cached = NB ? NB.getCachedWeather() : localStorage.getItem("wcache"); if (cached) window.onNativeWeather(cached, null); } catch (e) {}
  document.querySelectorAll(".btnRefresh").forEach(function (b) { b.onclick = refresh; });

  /* ---------- Cài đặt ---------- */
  var WTYPES = [
    { id: "clock", name: "Đồng hồ & Lịch", size: "4×2" }, { id: "date", name: "Ngày · Tuần · Âm lịch", size: "4×2" },
    
    
    { id: "compact", name: "Thanh gọn", size: "4×1" },
    { id: "summaryq", name: "Tổng hợp + Châm ngôn", size: "5×3" },
    { id: "map", name: "Bản đồ Việt Nam", size: "5×3" },
    { id: "art", name: "Nghệ thuật", size: "5×3" },
    { id: "bigcal", name: "Lịch tháng lớn", size: "5×3" },
    { id: "cda", name: "Đếm ngược", size: "4×2" }, { id: "cdb", name: "Đếm ngược 1 sự kiện", size: "2×2" }, { id: "cdc", name: "Đếm ngược", size: "5×3" }
  ];
  function renderBirthInfo() {
    var t = tuoiInfo();
    $("birthInfo").innerHTML = t ? "Âm lịch: <b>" + t.birthLunar + "</b><br>Tuổi <b>" + t.canChi + "</b> · mệnh " + t.menh : "Chưa nhập ngày sinh.";
  }
  $("birth").addEventListener("change", function () {
    setBirth(this.value); renderBirthInfo(); renderAgeCard(); renderSel();
    if (this.value) toast("Đã lưu ngày sinh");
  });

  /* ---------- Vị trí: tự động (GPS – mặc định) hoặc chọn tay (máy không có GPS) ---------- */
  function fmtTime(ts) { if (!ts) return "chưa có"; var d = new Date(ts); return pad(d.getHours()) + ":" + pad(d.getMinutes()) + " " + pad(d.getDate()) + "/" + pad(d.getMonth() + 1); }
  function renderLoc() {
    var L = { mode: "auto" }; try { L = NB && NB.getLocMode ? JSON.parse(NB.getLocMode()) : L; } catch (e) {}
    var man = L.mode === "manual";
    var h = '<label class="opt"><input type="radio" name="locm" value="auto"' + (man ? "" : " checked") + '><span><b>Tự động theo GPS</b><small>Mặc định – widget đổi theo nơi bạn đang đứng</small></span></label>' +
      '<label class="opt"><input type="radio" name="locm" value="manual"' + (man ? " checked" : "") + '><span><b>Chọn tay</b><small>Dùng cho máy không có GPS (máy tính bảng Wi-Fi) hoặc muốn xem thời tiết một nơi cố định</small></span></label>';
    if (man) {
      h += '<div style="margin:6px 0 4px">Đang dùng: <b>' + esc(L.name || "chưa chọn") + '</b></div>' +
        '<div style="display:flex;gap:8px"><input id="locQ" type="search" placeholder="Gõ tên phường, quận, tỉnh/thành…" style="flex:1;min-width:0"><button class="small" id="locGo">Tìm</button></div><div id="locRes"></div>';
    } else {
      var hasBg = true; try { hasBg = NB && NB.hasBgLocation ? NB.hasBgLocation() : true; } catch (e) {}
      h += hasBg ? '<div class="muted" style="margin-top:6px">Widget tự cập nhật đúng phường/xã nơi bạn đang ở, kể cả khi không mở app.</div>'
        : '<div class="muted" style="margin:6px 0 10px">Để widget tự đổi theo nơi bạn đang ở khi không mở app, chọn <b>“Luôn cho phép”</b> vị trí cho Lịch Việt.</div><button class="small" id="btnBg">Cho phép vị trí mọi lúc</button>';
    }
    if (NB) h += '<div class="muted" style="margin-top:10px;font-size:12px">Tình trạng: vị trí ' + (L.lat ? "có" + (L.acc > 0 && !man ? " (sai số ~" + Math.round(L.acc) + " m)" : "") + ", cập nhật " + fmtTime(man ? 0 : L.locTs).replace("chưa có", "—") : "<b>chưa có</b>") +
      " · thời tiết tải lúc " + fmtTime(L.wTs) + (L.perm || man ? "" : " · <b>chưa cấp quyền vị trí</b>") + "</div>";
    $("locPerm").innerHTML = h;
    if ($("btnBg")) $("btnBg").onclick = function () { NB.requestBgLocation(); };
    $("locPerm").querySelectorAll('input[name="locm"]').forEach(function (r) {
      r.onchange = function () {
        if (r.value === "auto") { if (NB) NB.setAutoLocation(); setSpin(true); toast("Đã chuyển về vị trí tự động theo GPS"); renderLoc(); }
        else renderLocManualOnly();
      };
    });
    if (man) bindLocSearch();
  }
  function renderLocManualOnly() {
    // Chưa đổi chế độ cho tới khi chọn được một địa điểm
    var L = {}; try { L = JSON.parse(NB.getLocMode()); } catch (e) {}
    $("locPerm").querySelector('input[value="manual"]').checked = true;
    var box = document.createElement("div");
    box.innerHTML = '<div style="margin:6px 0 4px" class="muted">Tìm và chạm vào một địa điểm để dùng cho app &amp; widget.</div>' +
      '<div style="display:flex;gap:8px"><input id="locQ" type="search" placeholder="Gõ tên phường, quận, tỉnh/thành…" style="flex:1;min-width:0"><button class="small" id="locGo">Tìm</button></div><div id="locRes"></div>';
    var old = $("locPerm").querySelector(".muted"); if (old) old.remove();
    var bb = $("btnBg"); if (bb) bb.remove();
    $("locPerm").insertBefore(box, $("locPerm").children[2] || null);
    bindLocSearch(); $("locQ").focus();
  }
  function bindLocSearch() {
    function go() {
      var q = ($("locQ").value || "").trim(); if (q.length < 2) return;
      $("locRes").innerHTML = '<div class="muted" style="padding:8px 0">Đang tìm…</div>';
      fetch("https://geocoding-api.open-meteo.com/v1/search?count=8&language=vi&format=json&name=" + encodeURIComponent(q))
        .then(function (r) { return r.json(); })
        .then(function (j) {
          var rs = (j && j.results) || [];
          if (!rs.length) { $("locRes").innerHTML = '<div class="muted" style="padding:8px 0">Không tìm thấy. Thử gõ tên tỉnh/thành hoặc bỏ dấu.</div>'; return; }
          $("locRes").innerHTML = rs.map(function (r, i) {
            var sub = [r.admin2, r.admin1, r.country].filter(Boolean).join(", ");
            return '<button class="calrow" data-i="' + i + '" style="width:100%;text-align:left;background:none;border:0;padding:9px 0;color:inherit"><span class="n"><b>' + esc(r.name) + "</b><small>" + esc(sub) + "</small></span></button>";
          }).join("");
          $("locRes").querySelectorAll("button").forEach(function (b) {
            b.onclick = function () {
              var r = rs[+b.getAttribute("data-i")];
              var name = [r.name, r.admin1 && r.admin1 !== r.name ? r.admin1 : ""].filter(Boolean).join(", ");
              if (NB) NB.setManualLocation(r.latitude, r.longitude, name);
              setSpin(true); toast("Đã chọn vị trí: " + name); renderLoc();
            };
          });
        })
        .catch(function () { $("locRes").innerHTML = '<div class="muted" style="padding:8px 0">Không kết nối được máy chủ tìm địa điểm. Kiểm tra mạng rồi thử lại.</div>'; });
    }
    $("locGo").onclick = go;
    $("locQ").onkeydown = function (e) { if (e.key === "Enter") go(); };
  }
  function renderSettings() {
    $("birth").value = getBirth(); renderBirthInfo();
    renderLoc();
    var hasCal = false; try { hasCal = NB ? NB.hasCalendar() && canWrite() : false; } catch (e) {}
    if (!hasCal) {
      $("calPerm").innerHTML = '<div class="muted" style="margin-bottom:10px">Cho phép Lịch Việt <b>đọc & ghi lịch</b> của máy để hiện lịch hẹn, thêm sự kiện (đồng bộ Google) và ghi ngày lễ Việt Nam.</div><button class="small" id="btnCal">Cho phép đọc & ghi lịch</button>';
      $("btnCal").onclick = function () { if (NB) NB.requestCalendar(); };
    } else {
      var cals = []; try { cals = JSON.parse(NB.listCalendars()); } catch (e) {}
      var hs = false; try { hs = NB.getHolidaySync(); } catch (e) {}
      $("calPerm").innerHTML = '<label class="chk" style="margin-bottom:4px"><input type="checkbox" id="holSync"' + (hs ? " checked" : "") + '> <span><b>Ghi ngày lễ Việt Nam vào lịch máy</b><br><small class="muted">Tạo lịch “Lịch Việt – Ngày lễ” (năm nay & năm sau) – xem được ở mọi ứng dụng lịch</small></span></label>' +
        '<div class="sec" style="margin-top:12px">LỊCH HIỂN THỊ TRÊN APP & WIDGET</div>' +
        cals.map(function (c) {
          var note = c.own ? "Ngày lễ do app ghi – app đã hiển thị sẵn" : c.lunar ? "Lịch âm – tự ẩn để tránh trùng (app đã tính âm lịch)" : c.holiday ? "Ngày lễ (chỉ lấy thêm ngày nghỉ bù)" : esc(c.account);
          var dis = c.own || c.lunar;
          return '<label class="calrow"><i style="background:' + c.color + '"></i><span class="n">' + esc(c.name) + "<small>" + note + '</small></span><input type="checkbox" data-id="' + c.id + '"' + (c.shown ? " checked" : "") + (dis ? " disabled" : "") + "></label>";
        }).join("");
      $("holSync").onchange = function () { NB.setHolidaySync(this.checked); toast(this.checked ? "Đang ghi ngày lễ vào lịch máy…" : "Đã gỡ lịch ngày lễ khỏi máy"); };
      $("calPerm").querySelectorAll("input[data-id]").forEach(function (x) { x.onchange = function () { NB.setCalendarShown(x.getAttribute("data-id"), x.checked); renderCal(); }; });
    }
    var cm = currentModel();
    $("models").innerHTML = WX.MODELS.map(function (m) {
      return '<label class="opt"><input type="radio" name="model" value="' + m.id + '"' + (m.id === cm ? " checked" : "") + "><span><b>" + m.name + "</b><small>" + m.note + "</small></span></label>";
    }).join("");
    $("models").querySelectorAll("input").forEach(function (r) {
      r.onchange = function () {
        if (NB) NB.setModel(r.value); else { localStorage.setItem("model", r.value); webRefresh(); }
        setSpin(true); toast("Đã đổi nguồn dự báo: " + r.parentNode.querySelector("b").textContent);
      };
    });
    var iv = 30; try { iv = NB ? NB.getInterval() : 30; } catch (e) {}
    $("interval").innerHTML = [15, 30, 60].map(function (v) { return '<button class="chp' + (v === iv ? " on" : "") + '" data-v="' + v + '">' + v + " phút</button>"; }).join("");
    $("interval").querySelectorAll("button").forEach(function (b) {
      b.onclick = function () { if (NB) NB.setInterval(parseInt(b.getAttribute("data-v"), 10)); renderSettings(); };
    });
    $("addWidgets").innerHTML = WTYPES.map(function (t) { return '<button class="wbtn" data-t="' + t.id + '"><b>' + t.name + "</b><small>" + t.size + "</small></button>"; }).join("");
    $("addWidgets").querySelectorAll("button").forEach(function (b) {
      b.onclick = function () { var ok = NB && NB.pinWidget(b.getAttribute("data-t")); if (!ok) toast("Giữ lâu màn hình chính → Tiện ích → Lịch Việt"); };
    });
    var list = []; try { list = NB ? JSON.parse(NB.listWidgets()) : []; } catch (e) {}
    $("myWidgets").innerHTML = list.length ? list.map(function (x) {
      var t = WTYPES.filter(function (y) { return y.id === x.type; })[0] || WTYPES[0];
      return '<div class="ev" style="align-items:center"><span>' + t.name + ' <small style="color:var(--tx3)">' + t.size + '</small></span><button class="small" data-id="' + x.id + '">Tùy chỉnh</button></div>';
    }).join("") : '<div class="muted">Chưa có widget nào trên màn hình chính.</div>';
    $("myWidgets").querySelectorAll("button").forEach(function (b) { b.onclick = function () { NB.configureWidget(parseInt(b.getAttribute("data-id"), 10)); }; });
  }
  document.addEventListener("visibilitychange", function () {
    if (document.hidden) return;
    lastKey = ""; tick();
    if ($("tab-set").classList.contains("active")) renderSettings();
  });

  tick(); setInterval(tick, 1000);
  refresh();
  setInterval(refresh, 30 * 60 * 1000);
})();
