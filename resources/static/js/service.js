document.addEventListener("DOMContentLoaded", () => {
    const storedUser = JSON.parse(localStorage.getItem("loggedInUser") || "null");
    const role = String(storedUser?.role || "").toLowerCase();

    if (storedUser?.name) {
        document.getElementById("accountServices")?.classList.remove("hidden");
    }

    const roleSections = {
        customer: "customerServices",
        supplier: "supplierServices",
        delivery: "deliveryServices"
    };

    const sectionId = roleSections[role];
    if (sectionId) {
        document.getElementById(sectionId)?.classList.remove("hidden");
    }
});
