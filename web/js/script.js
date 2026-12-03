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