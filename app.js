"use strict";

const categories = {
  INCOME: ["Salary", "Business", "Investment", "Gift", "Other"],
  EXPENSE: ["Food", "Transport", "Shopping", "Bills", "Health", "Entertainment", "Other"],
};

const state = {
  transactions: [],
  filter: "ALL",
  reportMonth: new Date(),
  toastTimeout: null,
};

const $ = (selector) => document.querySelector(selector);
const amountFormatter = new Intl.NumberFormat("en-IN", {
  style: "currency",
  currency: "INR",
  maximumFractionDigits: 2,
});

function formatAmount(amount) {
  return amountFormatter.format(amount);
}

function formatDate(value) {
  return new Intl.DateTimeFormat("en-IN", {
    day: "2-digit",
    month: "short",
    year: "numeric",
    timeZone: "UTC",
  }).format(new Date(`${value}T00:00:00Z`));
}

function escapeHtml(value) {
  return String(value).replace(/[&<>"']/g, (character) => ({
    "&": "&amp;",
    "<": "&lt;",
    ">": "&gt;",
    '"': "&quot;",
    "'": "&#39;",
  })[character]);
}

async function request(path, options = {}) {
  let response;
  try {
    response = await fetch(path, {
      ...options,
      headers: { "Content-Type": "application/json", ...options.headers },
    });
  } catch {
    throw new Error("Cannot reach the local app server. Check that it is still running.");
  }
  const payload = await response.json().catch(() => ({}));
  if (!response.ok) {
    throw new Error(payload.error || "The request could not be completed.");
  }
  return payload;
}

async function loadTransactions() {
  const payload = await request("/api/transactions");
  state.transactions = payload.transactions;
  renderAll();
}

function totals(transactions) {
  return transactions.reduce((result, transaction) => {
    result[transaction.type] += Number(transaction.amount);
    return result;
  }, { INCOME: 0, EXPENSE: 0 });
}

function renderDashboard() {
  const result = totals(state.transactions);
  $("#dashboard-income").textContent = formatAmount(result.INCOME);
  $("#dashboard-expenses").textContent = formatAmount(result.EXPENSE);
  $("#dashboard-balance").textContent = formatAmount(result.INCOME - result.EXPENSE);
  const recent = state.transactions.slice(0, 5);
  $("#recent-list").innerHTML = recent.length
    ? recent.map(renderTransactionCard).join("")
    : renderEmpty("No transactions yet", "Add your first income or expense to see it here.");
}

function renderTransactionCard(transaction, showActions = false) {
  const isIncome = transaction.type === "INCOME";
  const detail = transaction.description || formatDate(transaction.date);
  const actionButtons = showActions
    ? `<div class="row-actions">
        <button class="row-action" type="button" data-edit="${transaction.id}" aria-label="Edit transaction">Edit</button>
        <button class="row-action delete" type="button" data-delete="${transaction.id}" aria-label="Delete transaction">Delete</button>
      </div>`
    : "";
  return `<article class="transaction-card">
    <span class="transaction-symbol ${isIncome ? "" : "expense"}" aria-hidden="true">${isIncome ? "↓" : "↑"}</span>
    <div class="transaction-meta">
      <strong>${escapeHtml(transaction.category)}</strong>
      <span>${escapeHtml(detail)}</span>
    </div>
    <strong class="transaction-amount ${isIncome ? "income" : ""}">${isIncome ? "+" : "−"}${formatAmount(transaction.amount)}</strong>
    ${actionButtons}
  </article>`;
}

function renderEmpty(title, description) {
  return `<div class="empty-state"><span class="empty-symbol" aria-hidden="true">₹</span>
    <strong>${escapeHtml(title)}</strong><p>${escapeHtml(description)}</p></div>`;
}

function renderHistory() {
  const visible = state.transactions.filter((transaction) =>
    state.filter === "ALL" || transaction.type === state.filter);
  $("#history-list").innerHTML = visible.length
    ? visible.map((transaction) => renderTransactionCard(transaction, true)).join("")
    : renderEmpty(
      state.transactions.length ? "No matching transactions" : "Nothing recorded yet",
      "Your saved activity will appear here.",
    );
}

function renderReports() {
  const monthDate = new Date(state.reportMonth.getFullYear(), state.reportMonth.getMonth(), 1);
  const year = monthDate.getFullYear();
  const month = String(monthDate.getMonth() + 1).padStart(2, "0");
  const monthKey = `${year}-${month}`;
  const monthTransactions = state.transactions.filter((transaction) => transaction.date.startsWith(monthKey));
  const result = totals(monthTransactions);
  $("#report-month").textContent = new Intl.DateTimeFormat("en-IN", {
    month: "long",
    year: "numeric",
  }).format(monthDate);
  $("#report-income").textContent = formatAmount(result.INCOME);
  $("#report-expenses").textContent = formatAmount(result.EXPENSE);
  $("#report-savings").textContent = formatAmount(result.INCOME - result.EXPENSE);

  const largest = Math.max(result.INCOME, result.EXPENSE, 1);
  $("#income-bar").style.height = `${Math.max(3, (result.INCOME / largest) * 100)}%`;
  $("#expense-bar").style.height = `${Math.max(3, (result.EXPENSE / largest) * 100)}%`;

  const byCategory = new Map();
  monthTransactions.filter((item) => item.type === "EXPENSE").forEach((item) => {
    byCategory.set(item.category, (byCategory.get(item.category) || 0) + Number(item.amount));
  });
  const sorted = [...byCategory.entries()].sort((a, b) => b[1] - a[1]);
  const maxCategory = sorted.length ? sorted[0][1] : 0;
  $("#category-list").innerHTML = sorted.length
    ? sorted.map(([category, amount]) => `<div class="category-row">
        <div class="category-label"><span>${escapeHtml(category)}</span><strong>${formatAmount(amount)}</strong></div>
        <div class="progress-track"><div class="progress-bar" style="width:${(amount / maxCategory) * 100}%"></div></div>
      </div>`).join("")
    : `<p class="muted">No expenses in this month.</p>`;
}

function renderAll() {
  renderDashboard();
  renderHistory();
  renderReports();
}

function showView(name) {
  document.querySelectorAll(".view").forEach((view) => view.classList.add("hidden"));
  $(`#${name}-view`).classList.remove("hidden");
  document.querySelectorAll(".tab").forEach((tab) => {
    const active = tab.dataset.view === name;
    tab.classList.toggle("active", active);
    if (active) tab.setAttribute("aria-current", "page");
    else tab.removeAttribute("aria-current");
  });
  if (name === "reports") renderReports();
}

function showToast(message) {
  const toast = $("#toast");
  toast.textContent = message;
  toast.classList.add("show");
  clearTimeout(state.toastTimeout);
  state.toastTimeout = setTimeout(() => toast.classList.remove("show"), 2800);
}

function setCategories(type, selected = "") {
  const select = $("#category");
  select.innerHTML = `<option value="">Choose category</option>${categories[type]
    .map((category) => `<option value="${escapeHtml(category)}">${escapeHtml(category)}</option>`)
    .join("")}`;
  select.value = categories[type].includes(selected) ? selected : "";
}

function openDialog(transaction = null) {
  const form = $("#transaction-form");
  form.reset();
  $("#form-error").textContent = "";
  $("#transaction-id").value = transaction?.id || "";
  $("#dialog-title").textContent = transaction ? "Edit transaction" : "Add transaction";
  const type = transaction?.type || "EXPENSE";
  form.elements.type.value = type;
  setCategories(type, transaction?.category || "");
  $("#amount").value = transaction?.amount ?? "";
  $("#date").value = transaction?.date || new Date().toISOString().slice(0, 10);
  $("#description").value = transaction?.description || "";
  $("#transaction-dialog").showModal();
  $("#amount").focus();
}

async function submitTransaction(event) {
  event.preventDefault();
  const form = event.currentTarget;
  const amount = Number($("#amount").value);
  const payload = {
    amount,
    type: form.elements.type.value,
    category: $("#category").value,
    date: $("#date").value,
    description: $("#description").value.trim(),
  };
  if (!Number.isFinite(amount) || amount <= 0) {
    $("#form-error").textContent = "Enter an amount greater than zero.";
    return;
  }
  if (!payload.category || !payload.date) {
    $("#form-error").textContent = "Choose a category and date.";
    return;
  }
  const id = $("#transaction-id").value;
  try {
    await request(id ? `/api/transactions/${id}` : "/api/transactions", {
      method: id ? "PUT" : "POST",
      body: JSON.stringify(payload),
    });
    $("#transaction-dialog").close();
    await loadTransactions();
    showToast(id ? "Transaction updated." : "Transaction saved.");
  } catch (error) {
    $("#form-error").textContent = error.message;
  }
}

async function deleteTransaction(id) {
  const transaction = state.transactions.find((item) => item.id === id);
  if (!transaction || !window.confirm(`Delete ${transaction.category} transaction of ${formatAmount(transaction.amount)}?`)) {
    return;
  }
  try {
    await request(`/api/transactions/${id}`, { method: "DELETE" });
    await loadTransactions();
    showToast("Transaction deleted.");
  } catch (error) {
    showToast(error.message);
  }
}

function setDarkMode(enabled) {
  document.body.classList.toggle("dark", enabled);
  $("#settings-theme-toggle").checked = enabled;
  $("#theme-toggle").setAttribute("aria-pressed", String(enabled));
  localStorage.setItem("expense-tracker-dark-mode", String(enabled));
}

function bindEvents() {
  document.querySelectorAll("[data-view]").forEach((button) => {
    button.addEventListener("click", () => showView(button.dataset.view));
  });
  document.querySelectorAll("[data-add]").forEach((button) => {
    button.addEventListener("click", () => openDialog());
  });
  $("#add-transaction").addEventListener("click", () => openDialog());
  $("#close-dialog").addEventListener("click", () => $("#transaction-dialog").close());
  $("#transaction-form").addEventListener("submit", submitTransaction);
  document.querySelectorAll('input[name="type"]').forEach((radio) => {
    radio.addEventListener("change", (event) => setCategories(event.target.value));
  });
  document.querySelectorAll(".filter").forEach((button) => {
    button.addEventListener("click", () => {
      state.filter = button.dataset.filter;
      document.querySelectorAll(".filter").forEach((filter) =>
        filter.classList.toggle("active", filter === button));
      renderHistory();
    });
  });
  $("#history-list").addEventListener("click", (event) => {
    const editButton = event.target.closest("[data-edit]");
    const deleteButton = event.target.closest("[data-delete]");
    if (editButton) {
      const transaction = state.transactions.find((item) => item.id === Number(editButton.dataset.edit));
      if (transaction) openDialog(transaction);
    } else if (deleteButton) {
      deleteTransaction(Number(deleteButton.dataset.delete));
    }
  });
  $("#previous-month").addEventListener("click", () => {
    state.reportMonth = new Date(state.reportMonth.getFullYear(), state.reportMonth.getMonth() - 1, 1);
    renderReports();
  });
  $("#next-month").addEventListener("click", () => {
    state.reportMonth = new Date(state.reportMonth.getFullYear(), state.reportMonth.getMonth() + 1, 1);
    renderReports();
  });
  const savedTheme = localStorage.getItem("expense-tracker-dark-mode") === "true";
  setDarkMode(savedTheme);
  $("#theme-toggle").addEventListener("click", () => setDarkMode(!document.body.classList.contains("dark")));
  $("#settings-theme-toggle").addEventListener("change", (event) => setDarkMode(event.target.checked));
  $("#clear-data").addEventListener("click", async () => {
    if (!state.transactions.length) {
      showToast("There are no transactions to clear.");
      return;
    }
    if (!window.confirm("Permanently delete all transactions in the local database?")) return;
    try {
      await Promise.all(state.transactions.map((transaction) =>
        request(`/api/transactions/${transaction.id}`, { method: "DELETE" })));
      await loadTransactions();
      showToast("All transactions cleared.");
    } catch (error) {
      showToast(error.message);
    }
  });
}

async function start() {
  bindEvents();
  try {
    await loadTransactions();
  } catch (error) {
    $("#recent-list").innerHTML = renderEmpty("Could not load transactions", error.message);
    $("#history-list").innerHTML = renderEmpty("Could not load transactions", error.message);
  }
}

start();
