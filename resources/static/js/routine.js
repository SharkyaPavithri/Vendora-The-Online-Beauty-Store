function initRoutinePage() {
    const concernForm = document.getElementById("concernForm");
    const concernsContainer = document.getElementById("concernsContainer");
    const resultDiv = document.getElementById("result");
    if (!concernForm || !concernsContainer || !resultDiv) return;

    const plans = {
        skincare: {
            label: "Skincare",
            concerns: [
                { id: "oily", label: "Oily or combination skin", morning: ["p11", "p12"], evening: ["p6", "p11"] },
                { id: "dry", label: "Dry or tight skin", morning: ["p2", "p11", "p12"], evening: ["p2", "p10"] },
                { id: "tone", label: "Uneven tone", morning: ["p2", "p12"], evening: ["p2", "p10"] },
                { id: "dull", label: "Dull-looking skin", morning: ["p11", "p2"], evening: ["p2"] }
            ]
        },
        haircare: {
            label: "Haircare",
            concerns: [
                { id: "dry", label: "Dry or frizzy hair", morning: ["p4"], evening: ["p4"] },
                { id: "oily", label: "Oily scalp", morning: ["p4"], evening: ["p4"] },
                { id: "damaged", label: "Damaged hair", morning: ["p4"], evening: ["p4"] }
            ]
        },
        bodycare: {
            label: "Bodycare",
            concerns: [
                { id: "dry", label: "Dry skin", morning: ["p3"], evening: ["p3"] },
                { id: "rough", label: "Rough texture", morning: ["p3"], evening: ["p3"] },
                { id: "daily", label: "A simple daily routine", morning: ["p3"], evening: ["p3"] }
            ]
        }
    };

    const usage = {
        p2: "Apply 3–4 drops to clean skin, then follow with SPF in the morning.",
        p6: "Use two or three evenings a week, not every night.",
        p4: "Warm a few drops in your palms and press into mid-lengths and ends.",
        p3: "Apply to damp skin after bathing, starting at the driest areas.",
        p10: "Pat a pea-size amount around the orbital bone, morning and night.",
        p11: "Sweep over face after cleansing, before serum.",
        p12: "Use as the last morning step. Reapply if you are outdoors."
    };

    const params = new URLSearchParams(location.search);
    const category = params.get("category");
    const plan = plans[category];
    const picker = document.getElementById("categoryPicker");
    const feedbackForm = document.getElementById("feedbackSection");
    const formStatus = document.getElementById("formStatus");
    const user = (typeof VendoraStore !== "undefined" && VendoraStore.getUser) ? VendoraStore.getUser() : null;

    if (!plan) {
        picker?.classList.remove("hidden");
        return;
    }

    concernForm.classList.remove("hidden");
    document.getElementById("categoryTitle").textContent = plan.label + " routine";
    if (user?.name) document.getElementById("name").value = user.name;

    plan.concerns.forEach(concern => {
        const label = document.createElement("label");
        label.innerHTML = `<input type="checkbox" name="concern" value="${concern.id}"> <span>${concern.label}</span>`;
        concernsContainer.appendChild(label);
    });

    concernForm.addEventListener("submit", async (event) => {
        event.preventDefault();
        const name = document.getElementById("name").value.trim();
        const ageBand = document.getElementById("ageBand").value;
        const selected = [...concernForm.querySelectorAll("input[name=concern]:checked")].map(input => input.value);
        if (!name || !ageBand) {
            setStatus(formStatus, "Enter your name and age range.", true);
            return;
        }
        if (!selected.length) {
            setStatus(formStatus, "Choose at least one focus.", true);
            return;
        }
        const button = concernForm.querySelector("[type=submit]");
        button.disabled = true;
        setStatus(formStatus, "Matching products from the shop…");
        try {
            await VendoraStore.init();
            const products = new Map(VendoraStore.getProducts().map(product => [product.id, product]));
            const chosen = plan.concerns.filter(concern => selected.includes(concern.id));
            const morning = unique(chosen.flatMap(concern => concern.morning));
            const evening = unique(chosen.flatMap(concern => concern.evening));
            if (category === "skincare" && ageBand === "45+" && !evening.includes("p10")) evening.push("p10");
            const routine = {
                category,
                label: plan.label,
                name,
                ageBand,
                concerns: chosen.map(concern => concern.label),
                morning: steps(morning, products),
                evening: steps(evening, products),
                savedAt: new Date().toISOString()
            };
            if (!routine.morning.length && !routine.evening.length) {
                throw new Error("Those products are not available right now.");
            }
            localStorage.setItem("vendora_routine", JSON.stringify(routine));
            render(routine);
            feedbackForm?.classList.remove("hidden");
            setStatus(formStatus, "");
            resultDiv.scrollIntoView({ behavior: "smooth" });
        } catch (err) {
            setStatus(formStatus, err.message || "The shop catalog could not be loaded.", true);
        } finally {
            button.disabled = false;
        }
    });

    feedbackForm?.addEventListener("submit", (event) => {
        event.preventDefault();
        const rating = Number(document.getElementById("feedbackRating").value);
        const message = document.getElementById("feedbackMessage").value.trim();
        const status = document.getElementById("feedbackStatus");
        if (!rating) {
            setStatus(status, "Select a rating.", true);
            return;
        }
        if (!user?.token) {
            setStatus(status, "Sign in to save this rating.", true);
            return;
        }
        VendoraApi.post("/reviews", {
            rating,
            message: message || plan.label + " routine feedback",
            category: "routine",
            routineType: category
        }).then(() => {
            feedbackForm.innerHTML = `<h2>Thank you</h2><p>Your rating was saved.</p><p><a href="/Vendora/html/feedback.html">Read community feedback</a></p>`;
        }).catch(err => setStatus(status, err.message || "Could not save the rating.", true));
    });

    function unique(ids) {
        return [...new Set(ids)];
    }

    function steps(ids, products) {
        return ids.map(id => products.get(id)).filter(product => product && Number(product.stock) > 0);
    }

    function render(routine) {
        resultDiv.classList.remove("hidden");
        resultDiv.innerHTML = `
            <h2>${escapeHTML(routine.name)}, here is your ${escapeHTML(routine.label.toLowerCase())} routine</h2>
            <p>For ${escapeHTML(routine.ageBand)}. Focus: ${escapeHTML(routine.concerns.join(", "))}.</p>
            ${section("Morning", routine.morning)}
            ${section("Evening", routine.evening)}
            <p class="routine-note">This is general beauty guidance from the Vendora catalog. It is not a medical diagnosis. Patch-test a new product and stop if your skin reacts.</p>
        `;
    }

    function section(title, products) {
        if (!products.length) return "";
        return `<div class="routine-block"><h3>${title}</h3>${products.map(step).join("")}</div>`;
    }

    function step(product) {
        const note = usage[product.id] ? `<p class="routine-note">${escapeHTML(usage[product.id])}</p>` : "";
        const price = VendoraStore.formatCurrency(product.price);
        return `
            <article class="routine-step">
                <img src="/Vendora/images/${encodeURIComponent(product.image)}" alt="">
                <div>
                    <h3>${escapeHTML(product.name)}</h3>
                    <p>${escapeHTML(price)} · ${escapeHTML(product.category)}</p>
                    ${note}
                </div>
                <a class="btn btn-primary btn-compact" href="/Vendora/templates/guest/product.html?id=${encodeURIComponent(product.id)}">View</a>
            </article>
        `;
    }

    function setStatus(el, message, isError) {
        if (!el) return;
        el.textContent = message || "";
        el.style.color = isError ? "#9b2c2c" : "#2b241c";
        el.style.display = message ? "block" : "none";
    }

    function escapeHTML(value) {
        return String(value)
            .replace(/&/g, "&amp;")
            .replace(/</g, "&lt;")
            .replace(/>/g, "&gt;")
            .replace(/"/g, "&quot;");
    }
}

if (document.readyState === "loading") {
    document.addEventListener("DOMContentLoaded", initRoutinePage);
} else {
    initRoutinePage();
}
