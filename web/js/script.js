document.getElementById("loginForm").addEventListener("submit", async function (event) {

    event.preventDefault();

    const email = document.getElementById("email").value.trim();
    const password = document.getElementById("password").value;

    try {

        const CTX = location.pathname.replace(/\/[^/]*$/, "");

    const response = await fetch(CTX + "/login", {

            method: "POST",

            headers: {
                "Content-Type": "application/x-www-form-urlencoded"
            },

            body: new URLSearchParams({
                email: email,
                password: password
            })
        });

        const result = await response.json().catch(() => ({}));

        if (response.ok) {

            alert(result.message || "Logged in.");

            window.location.href = CTX + "/" + result.dashboard;

        } else {

            alert(result.message || response.statusText || "Login failed.");
        }

    } catch (error) {

        console.error("Login error:", error);

        alert("Unable to connect to the server.");
    }
});

// Show/hide password (eye toggle on the login form).
(function () {

    const toggle = document.getElementById("passwordToggle");
    const input = document.getElementById("password");

    if (!toggle || !input) {
        return;
    }

    const eyeOpen = toggle.querySelector(".eye-open");
    const eyeOff = toggle.querySelector(".eye-off");

    toggle.addEventListener("click", function () {

        const show = input.type === "password";

        input.type = show ? "text" : "password";

        eyeOpen.style.display = show ? "none" : "";
        eyeOff.style.display = show ? "" : "none";

        toggle.setAttribute("aria-label", show ? "Hide password" : "Show password");
        toggle.setAttribute("aria-pressed", String(show));
        toggle.setAttribute("title", show ? "Hide password" : "Show password");

        input.focus();
    });
})();