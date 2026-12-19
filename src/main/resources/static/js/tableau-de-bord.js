/*
 * Tableau de bord des administrateurs (accueil) : graphiques ECharts, même style qu'AFG-approv-achat.
 * Données : TDB (TableauDeBordService.calculer) et SUIVI (URL du suivi), posées par index.html.
 * Un clic sur une procédure ou une direction ouvre le suivi filtré.
 */
(function () {
    if (typeof echarts === 'undefined' || typeof TDB === 'undefined') return;

    // En mode sombre (css/theme-sombre.css) : encres et filets éclaircis, bleu nuit remplacé
    // par un bleu lisible sur fond sombre
    const SOMBRE = document.documentElement.getAttribute('data-theme') === 'sombre';
    const C = SOMBRE ? {
        ink: '#e4e7ee', ink2: '#a9b0bf', muted: '#7f8799', grid: '#222732', axis: '#343b49', surface: '#161a23',
        brand: '#8394ff', blue: '#4a8fe6',
        ok: '#3fbf5f', ko: '#e5484d', warn: '#e0a100', tooltip: '#1c212b', tooltipLine: '#2a303c'
    } : {
        ink: '#0f1b3d', ink2: '#535d75', muted: '#8a92a6', grid: '#eef0f5', axis: '#d5d9e3', surface: '#ffffff',
        brand: '#001051', blue: '#2a78d6',
        ok: '#198754', ko: '#c8323f', warn: '#e0a100', tooltip: '#fff', tooltipLine: '#e6e9f0'
    };
    // Les graphiques sont dessinés une fois : on recharge la page au changement de thème
    document.addEventListener('afg:theme', () => window.location.reload());
    const FONT = "Figtree, 'Segoe UI', sans-serif";
    const fmt = n => new Intl.NumberFormat('fr-FR').format(n || 0);
    const pct = (a, t) => t ? Math.round(a * 100 / t) : 0;

    const TOOLTIP = {
        backgroundColor: C.tooltip, borderColor: C.tooltipLine, borderWidth: 1, padding: [8, 12],
        textStyle: { color: C.ink, fontFamily: FONT, fontSize: 12 },
        extraCssText: 'border-radius:10px; box-shadow:0 8px 24px rgba(16,24,40,.12);'
    };
    const VALUE_AXIS = {
        type: 'value', minInterval: 1,
        axisLabel: { color: C.muted, fontSize: 11 },
        splitLine: { lineStyle: { color: C.grid } },
        axisLine: { show: false }, axisTick: { show: false }
    };
    const CAT_AXIS = {
        type: 'category',
        axisLabel: { color: C.ink2, fontSize: 11.5 },
        axisLine: { lineStyle: { color: C.axis } }, axisTick: { show: false }
    };
    const LEGEND = { top: 0, right: 0, icon: 'roundRect', itemWidth: 10, itemHeight: 10, textStyle: { color: C.ink2 } };

    const charts = [];
    function make(id, option, onClick) {
        const el = document.getElementById(id);
        if (!el) return null;
        const ch = echarts.init(el, null, { renderer: 'svg' });
        ch.setOption(Object.assign({
            textStyle: { fontFamily: FONT },
            animationDuration: 700, animationEasing: 'cubicOut',
            tooltip: TOOLTIP
        }, option));
        if (onClick) {
            ch.on('click', onClick);
            ch.on('mouseover', () => el.style.cursor = 'pointer');
            ch.on('mouseout', () => el.style.cursor = 'default');
        }
        charts.push(ch);
        return ch;
    }
    function empty(text) {
        return { title: { text: text || 'Aucun quiz pour le moment', left: 'center', top: 'middle',
            textStyle: { color: C.muted, fontSize: 13, fontWeight: 500, fontFamily: FONT } } };
    }
    const bar = (name, data, color, top, horizontal) => ({
        name, type: 'bar', stack: 'total', barMaxWidth: horizontal ? 18 : 34, data,
        itemStyle: { color, borderColor: C.surface, borderWidth: 1,
            borderRadius: top ? (horizontal ? [0, 4, 4, 0] : [4, 4, 0, 0]) : 0 },
        emphasis: { focus: 'series' }
    });
    const suivi = params => SUIVI + '?' + new URLSearchParams(params).toString();

    // ── Tendance des quiz passés (30 j vs 30 j précédents)
    document.querySelectorAll('.db-tendance').forEach(el => {
        const a = Number(el.dataset.actuel), b = Number(el.dataset.avant);
        if (!b) { el.style.display = 'none'; return; }
        const t = Math.round((a - b) * 100 / b);
        el.innerHTML = '<i class="fas ' + (t > 0 ? 'fa-arrow-up' : t < 0 ? 'fa-arrow-down' : 'fa-minus') + ' me-1"></i>'
            + (t > 0 ? '+' : '') + t + ' %';
        el.classList.add(t > 0 ? 'hausse' : t < 0 ? 'baisse' : 'stable');
        el.title = 'Par rapport aux 30 jours précédents (' + fmt(b) + ' quiz)';
    });

    const k = TDB.kpi || {};

    // ── 1. Quiz passés par semaine (acquis / formation requise)
    const sem = TDB.semaines || [];
    const semVide = sem.every(s => !s.acquis && !s.formation);
    make('graphSemaines', semVide ? empty() : {
        legend: LEGEND,
        grid: { left: 8, right: 8, top: 40, bottom: 4, containLabel: true },
        tooltip: Object.assign({}, TOOLTIP, {
            trigger: 'axis', axisPointer: { type: 'shadow', shadowStyle: { color: 'rgba(42,120,214,.06)' } },
            formatter: ps => {
                const tot = ps.reduce((s, p) => s + (p.value || 0), 0);
                return '<b>Semaine du ' + ps[0].name + '</b><br>'
                    + ps.slice().reverse().map(p => p.marker + p.seriesName + ' <b>' + fmt(p.value) + '</b>').join('<br>')
                    + '<br>Total <b>' + fmt(tot) + '</b>' + (tot ? ' · réussite ' + pct(ps[0].value, tot) + ' %' : '');
            }
        }),
        xAxis: Object.assign({}, CAT_AXIS, { data: sem.map(s => s.semaine) }),
        yAxis: VALUE_AXIS,
        series: [
            bar('Acquis', sem.map(s => s.acquis), C.ok),
            bar('Formation requise', sem.map(s => s.formation), C.ko, true)
        ]
    });

    // ── 2. Situation actuelle (donut, total au centre)
    const situation = [
        { value: k.acquis, name: 'Acquis', itemStyle: { color: C.ok }, filtre: { resultat: 'ACQUIS' } },
        { value: k.aRepasser, name: 'À repasser', itemStyle: { color: C.warn }, filtre: { resultat: 'FORMATION_REQUISE' } },
        { value: k.bloques, name: 'Bloqués', itemStyle: { color: C.ko }, lien: document.querySelector('.kpi-lien') }
    ];
    const totalSituation = situation.reduce((s, d) => s + (d.value || 0), 0);
    make('graphSituation', !totalSituation ? empty() : {
        legend: { bottom: 0, icon: 'circle', itemWidth: 8, itemHeight: 8, itemGap: 14, textStyle: { color: C.ink2 },
            formatter: name => name + '  ' + pct(situation.find(d => d.name === name).value, totalSituation) + ' %' },
        tooltip: Object.assign({}, TOOLTIP, { trigger: 'item',
            formatter: p => p.marker + p.name + ' : <b>' + fmt(p.value) + '</b> (' + p.percent + ' %)' }),
        title: { text: fmt(totalSituation), subtext: 'collaborateur × procédure', left: 'center', top: '33%',
            textStyle: { fontSize: 26, fontWeight: 800, color: C.ink, fontFamily: FONT },
            subtextStyle: { fontSize: 11, color: C.muted, fontFamily: FONT }, itemGap: 2 },
        series: [{
            type: 'pie', radius: ['58%', '78%'], center: ['50%', '44%'], padAngle: 2, itemStyle: { borderRadius: 6 },
            label: { show: false }, labelLine: { show: false }, emphasis: { scale: true, scaleSize: 5 },
            data: situation
        }]
    }, p => {
        const d = situation[p.dataIndex];
        if (d.lien) window.location.href = d.lien.href;
        else window.location.href = suivi(d.filtre);
    });

    // ── 3. Réussite par procédure (barres horizontales empilées, la plus difficile en haut)
    const procs = (TDB.procedures || []).slice()
        .sort((a, b) => pct(b.acquis, b.evalues) - pct(a.acquis, a.evalues) || a.reference.localeCompare(b.reference));
    make('graphProcedures', !procs.some(p => p.evalues) ? empty() : {
        legend: LEGEND,
        grid: { left: 8, right: 16, top: 36, bottom: 4, containLabel: true },
        tooltip: Object.assign({}, TOOLTIP, {
            trigger: 'axis', axisPointer: { type: 'shadow', shadowStyle: { color: 'rgba(42,120,214,.06)' } },
            formatter: ps => {
                const p = procs[ps[0].dataIndex];
                return '<b>' + p.reference + '</b><br><span style="color:' + C.ink2 + '">' + p.titre + '</span><br>'
                    + ps.map(s => s.marker + s.seriesName + ' <b>' + fmt(s.value) + '</b>').join('<br>')
                    + '<br>Réussite <b>' + pct(p.acquis, p.evalues) + ' %</b>'
                    + (p.noteMoyenne != null ? ' · note moyenne <b>' + String(p.noteMoyenne).replace('.', ',') + ' / 10</b>' : '');
            }
        }),
        xAxis: VALUE_AXIS,
        yAxis: Object.assign({}, CAT_AXIS, { data: procs.map(p => p.reference) }),
        series: [
            bar('Acquis', procs.map(p => p.acquis), C.ok, false, true),
            bar('Formation requise', procs.map(p => p.formation), C.ko, true, true)
        ]
    }, p => window.location.href = suivi({ procedure: procs[p.dataIndex].id }));

    // ── 4. Répartition des notes, avec le seuil de réussite
    const notes = TDB.notes || [];
    const seuil = k.seuil;
    make('graphNotes', !notes.some(n => n) ? empty() : {
        grid: { left: 8, right: 8, top: 24, bottom: 4, containLabel: true },
        tooltip: Object.assign({}, TOOLTIP, { trigger: 'axis', axisPointer: { type: 'shadow', shadowStyle: { color: 'rgba(42,120,214,.06)' } },
            formatter: ps => 'Note <b>' + ps[0].name + ' / 10</b> : ' + fmt(ps[0].value) + ' quiz' }),
        xAxis: Object.assign({}, CAT_AXIS, { data: notes.map((_, i) => String(i)), name: 'note / 10',
            nameLocation: 'middle', nameGap: 26, nameTextStyle: { color: C.muted, fontSize: 11 } }),
        yAxis: VALUE_AXIS,
        series: [{
            type: 'bar', barMaxWidth: 30,
            data: notes.map((v, i) => ({ value: v,
                itemStyle: { color: seuil != null && i >= seuil ? C.ok : C.ko, borderRadius: [4, 4, 0, 0] } })),
            markLine: seuil == null ? undefined : {
                silent: true, symbol: 'none',
                lineStyle: { color: C.brand, type: 'dashed', width: 1.5 },
                label: { formatter: 'Seuil ' + seuil, color: C.brand, fontSize: 11, position: 'insideEndTop' },
                data: [{ xAxis: String(seuil) }]
            }
        }]
    });

    // ── 5. Réussite par direction du collaborateur (les 10 directions les plus évaluées)
    const dirs = (TDB.directions || []).slice(0, 10).reverse();
    make('graphDirections', !dirs.length ? empty() : {
        legend: LEGEND,
        grid: { left: 8, right: 16, top: 36, bottom: 4, containLabel: true },
        tooltip: Object.assign({}, TOOLTIP, {
            trigger: 'axis', axisPointer: { type: 'shadow', shadowStyle: { color: 'rgba(42,120,214,.06)' } },
            formatter: ps => {
                const d = dirs[ps[0].dataIndex];
                return '<b>' + d.direction + '</b><br>'
                    + ps.map(s => s.marker + s.seriesName + ' <b>' + fmt(s.value) + '</b>').join('<br>')
                    + '<br>Réussite <b>' + pct(d.acquis, d.acquis + d.formation) + ' %</b>';
            }
        }),
        xAxis: VALUE_AXIS,
        yAxis: Object.assign({}, CAT_AXIS, { data: dirs.map(d => d.direction) }),
        series: [
            bar('Acquis', dirs.map(d => d.acquis), C.ok, false, true),
            bar('Formation requise', dirs.map(d => d.formation), C.ko, true, true)
        ]
    }, p => {
        const d = dirs[p.dataIndex];
        if (d.id != null) window.location.href = suivi({ directionCollaborateur: d.id });
    });

    // Largeur recalculée quand la fenêtre ou le menu latéral change de taille
    window.addEventListener('resize', () => charts.forEach(c => c.resize()));
})();
