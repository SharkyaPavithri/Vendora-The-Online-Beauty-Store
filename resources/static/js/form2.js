// Form data: delivery, supplier, and routine form inputs, validations, submissions
document.addEventListener("DOMContentLoaded", () => {

    /* Category Toggle (Supplier Products) */
    const categoryCheckboxes = document.querySelectorAll('input[name="productCategories[]"]');
    const productSections = document.querySelectorAll('.form-grid .routine');
    const updateCategorySections = () => {
        productSections.forEach(section => {
            const category = section.dataset.category;
            const isChecked = document.querySelector(`input[name="productCategories[]"][value="${category}"]`)?.checked;
            section.style.display = isChecked ? 'block' : 'none';
            const textarea = section.querySelector('textarea');
            if (textarea) textarea.required = isChecked;
        });
    };
    categoryCheckboxes.forEach(cb => cb.addEventListener('change', updateCategorySections));
    updateCategorySections();

    /* Vehicle Selection */
    const vehicleSelect = document.getElementById("vehicleFilter");
    const vehicleSections = {
        bike: document.querySelector(".bike"),
        car: document.querySelector(".car"),
        van: document.querySelector(".van")
    };
    const vehicleInputs = {
        bike: ["bikeModel", "bikePlate"],
        car: ["carModel", "carPlate"],
        van: ["vanModel", "vanPlate"]
    };
    const updateVehicleSection = () => {
        const selected = vehicleSelect?.value;
        Object.keys(vehicleSections).forEach(type => {
            const sec = vehicleSections[type];
            if (!sec) return;
            sec.style.display = (type === selected) ? 'block' : 'none';
            vehicleInputs[type].forEach(id => {
                const input = document.getElementById(id);
                if (input) {
                    input.required = (type === selected);
                    if (type !== selected) input.value = "";
                }
            });
        });
    };
    vehicleSelect?.addEventListener("change", updateVehicleSection);
    updateVehicleSection(); // initialize

    /* Province → District Logic */
    const province = document.getElementById("province");
    const district = document.getElementById("district");
    const districts = {
        western: ["Colombo", "Gampaha", "Kalutara"],
        central: ["Kandy", "Matale", "Nuwara Eliya"],
        southern: ["Galle", "Matara", "Hambantota"],
        eastern: ["Ampara", "Batticaloa", "Trincomalee"],
        northCentral: ["Anuradhapura", "Polonnaruwa"],
        northern: ["Jaffna", "Kilinochchi", "Mannar", "Mullaitivu", "Vavuniya"],
        northWestern: ["Kurunegala", "Puttalam"],
        uva: ["Badulla", "Moneragala"],
        sabaragamuwa: ["Ratnapura", "Kegalle"]
    };

    province?.addEventListener("change", () => {
        if (!district) return;
        district.innerHTML = '<option value="">Select District</option>';
        (districts[province.value] || []).forEach(d => {
            const opt = document.createElement("option");
            opt.value = d;
            opt.textContent = d;
            district.appendChild(opt);
        });
    });

});

/* Global Cancel Function */
function cancelForm() {
    if (confirm("Cancel registration? All entered data will be lost.")) {
        window.location.href = "/Vendora/";
    }
}