const signup = document.getElementById("joinForm");
const routes = signup.dataset;
const emailInput = signup.elements.email;
const message = document.getElementById("emailLabel");
const send = document.getElementById("sendCodeBtn");
const verify = document.getElementById("verifyCodeBtn");
let verifiedAddress = "";

if (window.kakao?.Postcode) {
  const lookup = document.getElementById("searchAddress");
  lookup.hidden = false;
  lookup.addEventListener("click", () => {
    new window.kakao.Postcode({oncomplete(result) {
      document.getElementById("address1").value = result.address;
      document.getElementById("address2").focus();
    }}).open();
  });
}

function checkAvailability(input, url, name, label, available, taken) {
  input.addEventListener("input", async () => {
    const value = input.value;
    if (input === emailInput) {
      verifiedAddress = "";
      send.disabled = true;
      document.getElementById("verifyCodeWrap").style.display = "none";
    }
    if (!value || !input.validity.valid) return;
    try {
      const response = await fetch(url + "?" + new URLSearchParams({[name]: value}));
      if (!response.ok) throw new Error();
      const exists = await response.json();
      if (input.value !== value) return;
      label.textContent = exists ? taken : available;
      if (input === emailInput) send.disabled = exists;
    } catch {
      label.textContent = "중복 확인을 다시 시도해주세요.";
    }
  });
}
checkAvailability(signup.elements.memberId, routes.checkId, "id", document.getElementById("idLabel"), "사용 가능한 아이디입니다.", "사용할 수 없는 아이디입니다.");
checkAvailability(signup.elements.nickName, routes.checkNick, "nickName", document.getElementById("nickLabel"), "사용 가능한 닉네임입니다.", "이미 사용 중인 닉네임입니다.");
checkAvailability(emailInput, routes.checkEmail, "email", message, "사용 가능한 이메일입니다.", "이미 사용 중인 이메일입니다.");

async function postCode(url, data) {
  try {
    const response = await fetch(url, {
      method: "POST",
      headers: {[routes.csrfHeader]: routes.csrfToken},
      body: new URLSearchParams(data)
    });
    return response.ok && (await response.text()) === "success";
  } catch {
    return false;
  }
}
send.addEventListener("click", async () => {
  const address = emailInput.value;
  const sent = await postCode(routes.sendCode, {email: address});
  if (emailInput.value !== address) return;
  document.getElementById("verifyCodeWrap").style.display = "block";
  message.textContent = sent ? "발송한 인증번호를 입력해주세요." : "이메일을 확인하고 잠시 후 다시 시도해주세요.";
});
verify.addEventListener("click", async () => {
  const address = emailInput.value;
  const value = document.getElementById("verifyCodeInput").value;
  const confirmed = await postCode(routes.verifyCode, {email: address, code: value});
  if (emailInput.value !== address) return;
  verifiedAddress = confirmed ? address : "";
  message.textContent = confirmed ? "이메일을 확인했습니다." : "인증번호를 확인해주세요.";
});
signup.addEventListener("submit", (event) => {
  if (!verifiedAddress || verifiedAddress !== emailInput.value) {
    event.preventDefault();
    message.textContent = "먼저 이메일 인증을 완료해주세요.";
    return;
  }
  if (signup.elements.password.value !== document.getElementById("passwordConfirm").value) {
    event.preventDefault();
    document.getElementById("passwordConfirmLabel").textContent = "비밀번호가 일치하지 않습니다.";
    return;
  }
  signup.elements.address.value = [document.getElementById("address1").value, document.getElementById("address2").value].join(" ").trim();
});
