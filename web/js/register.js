document.getElementById("registerForm").addEventListener("submit", async function (event) {

    event.preventDefault();

    const name = document.getElementById("name").value.trim();
    const email = document.getElementById("email").value.trim();
    const password = document.getElementById("password").value;
    const confirmPassword = document.getElementById("confirmPassword").value;

    const formMessage = document.getElementById("formMessage");
    function showError(message) {
        if (formMessage) {
            formMessage.textContent = message;
            formMessage.classList.add("error");
            formMessage.classList.remove("success");
        } else {
            alert(message);
        }
    }

    if (name.length < 2) {
        showError("Please enter your full name.");
        return;
    }

    if (!/^[^\s@]+@[^\s@]+\.[^\s@]+$/.test(email)) {
        showError("Please enter a valid email address.");
        return;
    }

    if (password.length < 8) {
        showError("Password must be at least 8 characters.");
        return;
    }

    if (password !== confirmPassword) {
        showError("Passwords do not match!");
        return;
    }

    try {

        const response = await fetch("register", {
            method: "POST",
            headers: {
                "Content-Type": "application/x-www-form-urlencoded"
            },
            body: new URLSearchParams({
                name: name,
                email: email,
                password: password,
                confirmPassword: confirmPassword
            })
        });

        const result = await response.json().catch(() => ({}));

        if (response.ok) {

            alert(result.message);

            document.getElementById("registerForm").reset();

            window.location.href = "login.html";

        } else {

            showError(result.message || response.statusText || "Registration failed.");
        }

    } catch (error) {

        console.error("Registration error:", error);

        alert("Unable to connect to the server.");
    }
});

// Show/hide password toggles (password + confirm password).
function setupPasswordToggle(toggleId, inputId) {

    const toggle = document.getElementById(toggleId);
    const input = document.getElementById(inputId);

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
}

setupPasswordToggle("passwordToggle", "password");
setupPasswordToggle("confirmPasswordToggle", "confirmPassword");