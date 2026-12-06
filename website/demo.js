const signal = document.querySelector("#connection");
const statusLine = document.querySelector("#monitor-status");
const checkIn = document.querySelector("#check-in");
const help = document.querySelector("#demo-help");
const simulate = document.querySelector("#simulate");
const confirm = document.querySelector("#confirm");
let on4g = false;

simulate.addEventListener("click", () => {
  on4g = !on4g;
  signal.textContent = on4g ? "4G" : "5G";
  statusLine.textContent = on4g ? "Switched to reported 4G" : "Reported 5G restored · Monitoring";
  checkIn.hidden = !on4g;
  help.textContent = on4g ? "Confirm to quiet this incident." : "Alerts resume after a stable 5G return.";
  simulate.textContent = on4g ? "Restore 5G →" : "Simulate 4G switch →";
});

confirm.addEventListener("click", () => {
  statusLine.textContent = "Reported 4G · Intentional mode";
  help.textContent = "Alerts stay quiet until 5G returns.";
  simulate.focus();
  checkIn.hidden = true;
});
