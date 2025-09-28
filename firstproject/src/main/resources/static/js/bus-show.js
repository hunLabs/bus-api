function setStar(btn, on) {
    btn.setAttribute('aria-pressed', on ? 'true' : 'false');
    btn.textContent = on ? '★' : '☆';
}

async function addFavorite(dep, arr) {
    const res = await fetch('/api/favorites', {
        method: 'POST',
        headers: { 'Content-Type': 'application/json' },
        body: JSON.stringify({ depPlace: dep, arrPlace: arr })
    });
    if (!res.ok) throw new Error(`POST /api/favorites ${res.status}`);
    return await res.json(); // FavoriteRes (id 포함)
}

async function deleteFavoriteById(id) {
    const res = await fetch(`/api/favorites/${id}`, { method: 'DELETE' });
    if (!res.ok) throw new Error(`DELETE /api/favorites/${id} ${res.status}`);
}

async function initFavButtonsBatch(){
    const buttons = Array.from(document.querySelectorAll('.fav-btn'));
    if (buttons.length === 0) return;

    // 유니크 dep/arr 집합
    const uniq = new Map();
    buttons.forEach(btn => {
        const dep = btn.dataset.dep, arr = btn.dataset.arr;
        const key = `${dep}|${arr}`;
        if (!uniq.has(key)) uniq.set(key, { depPlace: dep, arrPlace: arr });
    });

    try {
        const res = await fetch('/api/favorites/batch-exists', {
            method: 'POST',
            headers: {'Content-Type': 'application/json'},
            body: JSON.stringify({ items: Array.from(uniq.values()) })
        });
        if (!res.ok) throw new Error(`POST /api/favorites/batch-exists ${res.status}`);
        const data = await res.json();

        const map = new Map();
        for (const r of (data.results || [])) {
            map.set(`${r.depPlace}|${r.arrPlace}`, r);
        }

        buttons.forEach(btn => {
            const key = `${btn.dataset.dep}|${btn.dataset.arr}`;
            const entry = map.get(key);
            if (entry && entry.exists) {
                btn.dataset.favId = entry.id ? String(entry.id) : '';
                setStar(btn, true);
            } else {
                btn.dataset.favId = '';
                setStar(btn, false);
            }
        });
    } catch (e) {
        console.error(e);
    }
}

document.addEventListener('DOMContentLoaded', () => {
    initFavButtonsBatch();

    document.addEventListener('click', async (ev) => {
        const btn = ev.target.closest('.fav-btn');
        if (!btn) return;

        if (btn.disabled) return;
        btn.disabled = true;

        const dep = btn.dataset.dep || '';
        const arr = btn.dataset.arr || '';
        const isOn = btn.getAttribute('aria-pressed') === 'true';

        try {
            if (!isOn) {
                const saved = await addFavorite(dep, arr);
                btn.dataset.favId = String(saved.id || '');
                setStar(btn, true);
            } else {
                let id = btn.dataset.favId;
                if (!id || id.length === 0) {
                    const saved = await addFavorite(dep, arr);
                    id = String(saved.id || '');
                }
                if (!id) throw new Error('즐겨찾기 id를 확인할 수 없습니다.');
                await deleteFavoriteById(id);
                btn.dataset.favId = '';
                setStar(btn, false);
            }
        } catch (e) {
            console.error(e);
            alert('요청 중 오류가 발생했습니다. 다시 시도해주세요.');
        } finally {
            btn.disabled = false;
        }
    });
});
