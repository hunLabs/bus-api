(function () {
    function initDatePicker() {
        if (typeof flatpickr !== "function") return; // CDN 로드 실패 대비

        // 날짜 flatpickr
        flatpickr("#date", {
            dateFormat: "Y-m-d",      // @DateTimeFormat(yyyy-MM-dd)과 맞춤
            defaultDate: new Date(),  // 오늘 날짜 기본값
            // minDate: "today",      // 필요 시 주석 해제
            locale: "ko"
        });

        // 시간 flatpickr
        flatpickr("#time", {
            enableTime: true,
            noCalendar: true,
            time_24hr: true,
            minuteIncrement: 15,
            dateFormat: "H:i",
            locale: "ko"
        });
    }

    function wireFormSubmit() {
        const form = document.querySelector('form[action="/bus/api-search"]');
        if (!form) return;

        form.addEventListener("submit", () => {
            const dateStr = document.getElementById("date").value; // yyyy-MM-dd
            const timeStr = document.getElementById("time").value;
            const afterEl = document.getElementById("after");

            const ymd = (dateStr || "").replaceAll("-", ""); // yyyyMMdd

            if (!timeStr) {
                afterEl.value = ymd + "0000"; // 시간 미선택이면 00:00
                return;
            }
            const hhmm = timeStr.replaceAll(":", ""); // HHmm
            afterEl.value = ymd + hhmm;               // yyyyMMddHHmm
        });
    }

    function presetSelectsFromQuery() {
        const p = new URLSearchParams(location.search);
        const dep = p.get("prefDepId");
        const arr = p.get("prefArrId");

        const depSel = document.getElementById("depSelect");
        const arrSel = document.getElementById("arrSelect");

        if (dep && depSel) depSel.value = dep;
        if (arr && arrSel) arrSel.value = arr;
    }

    document.addEventListener("DOMContentLoaded", function () {
        initDatePicker();
        wireFormSubmit();
        presetSelectsFromQuery();
    });
})();
