/* Bookkeeper 账号接口测试页：原生 JavaScript，无第三方依赖。 */
(function () {
  'use strict';

  var API = {
    register: '/api/v1/auth/register',
    login: '/api/v1/auth/login',
    me: '/api/v1/users/me'
  };
  var IS_TEST = window.__BK_ACCOUNT_TEST__ === true;
  var REQUEST_TIMEOUT_MS = IS_TEST && Number(window.__BK_ACCOUNT_TEST_TIMEOUT_MS__)
    ? Number(window.__BK_ACCOUNT_TEST_TIMEOUT_MS__)
    : 15000;

  /* Token 只存在此闭包内；不写入 DOM、URL、存储或日志。 */
  var session = null;

  var el = {};

  function byId(id) {
    return document.getElementById(id);
  }

  function cacheElements() {
    el.pageStatus = byId('page-status');
    el.loggedOut = byId('logged-out');
    el.sessionPanel = byId('session-panel');
    el.registerForm = byId('register-form');
    el.registerEmail = byId('register-email');
    el.registerPassword = byId('register-password');
    el.registerConfirm = byId('register-confirm');
    el.registerSubmit = byId('register-submit');
    el.registerStatus = byId('register-status');
    el.loginForm = byId('login-form');
    el.loginEmail = byId('login-email');
    el.loginPassword = byId('login-password');
    el.loginSubmit = byId('login-submit');
    el.loginStatus = byId('login-status');
    el.userId = byId('user-id');
    el.userEmail = byId('user-email');
    el.userStatus = byId('user-status');
    el.userCreated = byId('user-created');
    el.sessionExpiry = byId('session-expiry');
    el.refreshUser = byId('refresh-user');
    el.logout = byId('logout');
    el.sessionStatus = byId('session-status');
  }

  function setMessage(node, message, kind) {
    if (!node) { return; }
    node.textContent = message || '';
    if (kind) {
      node.setAttribute('data-kind', kind);
    } else {
      node.removeAttribute('data-kind');
    }
  }

  function setPageMessage(message, kind) {
    if (!el.pageStatus) { return; }
    el.pageStatus.textContent = message || '';
    el.pageStatus.hidden = !message;
    if (kind) {
      el.pageStatus.setAttribute('data-kind', kind);
    } else {
      el.pageStatus.removeAttribute('data-kind');
    }
  }

  function setBusy(button, busy, label) {
    if (!button) { return; }
    button.disabled = busy;
    if (busy) {
      button.setAttribute('data-label', button.textContent || '');
      button.textContent = label || '请求中…';
    } else if (button.hasAttribute('data-label')) {
      button.textContent = button.getAttribute('data-label');
      button.removeAttribute('data-label');
    }
  }

  function normalizeEmail(value) {
    return String(value || '').trim().toLowerCase();
  }

  function isEmail(value) {
    return /^[^\s@]+@[^\s@]+\.[^\s@]+$/.test(normalizeEmail(value));
  }

  function clearFormSecrets(form) {
    if (!form) { return; }
    var password = form.querySelector('input[type="password"]');
    if (password) { password.value = ''; }
    var confirm = form.querySelector('input[name="confirm"]');
    if (confirm) { confirm.value = ''; }
  }

  function showLoggedOut(message, kind) {
    if (el.loggedOut) { el.loggedOut.hidden = false; }
    if (el.sessionPanel) { el.sessionPanel.hidden = true; }
    setPageMessage(message || '', kind || '');
  }

  function showSession() {
    if (el.loggedOut) { el.loggedOut.hidden = true; }
    if (el.sessionPanel) { el.sessionPanel.hidden = false; }
    setPageMessage('', '');
  }

  function setSession(token, email, expiresInSeconds) {
    session = {
      token: String(token),
      email: normalizeEmail(email),
      expiresInSeconds: Number(expiresInSeconds) || 0
    };
    showSession();
    renderSession();
  }

  function clearSession(message, kind) {
    session = null;
    clearUserFields();
    showLoggedOut(message || '', kind || '');
  }

  function clearUserFields() {
    if (el.userId) { el.userId.textContent = '—'; }
    if (el.userEmail) { el.userEmail.textContent = '—'; }
    if (el.userStatus) { el.userStatus.textContent = '—'; }
    if (el.userCreated) { el.userCreated.textContent = '—'; }
    if (el.sessionExpiry) { el.sessionExpiry.textContent = '—'; }
    setMessage(el.sessionStatus, '', '');
  }

  function renderSession(user) {
    if (!session) { return; }
    showSession();
    if (el.userId) { el.userId.textContent = user && user.id ? user.id : '—'; }
    if (el.userEmail) { el.userEmail.textContent = user && user.email ? user.email : session.email; }
    if (el.userStatus) { el.userStatus.textContent = user && user.status ? user.status : '—'; }
    if (el.userCreated) { el.userCreated.textContent = user && user.created_at ? user.created_at : '—'; }
    if (el.sessionExpiry) {
      el.sessionExpiry.textContent = formatExpiry(session.expiresInSeconds);
    }
  }

  function formatExpiry(seconds) {
    var value = Number(seconds);
    if (!value || value < 0) { return '—'; }
    if (value >= 86400 && value % 86400 === 0) {
      return '约 ' + (value / 86400) + ' 天（后端 expires_in=' + value + ' 秒）';
    }
    if (value >= 3600 && value % 3600 === 0) {
      return '约 ' + (value / 3600) + ' 小时（后端 expires_in=' + value + ' 秒）';
    }
    return value + ' 秒';
  }

  function parseBody(text) {
    if (!text) { return null; }
    try {
      return JSON.parse(text);
    } catch (_) {
      return null;
    }
  }

  function retryAfterSeconds(response) {
    var raw = response && response.headers && response.headers.get
      ? response.headers.get('Retry-After')
      : null;
    var value = parseInt(raw || '', 10);
    return isNaN(value) || value < 0 ? null : value;
  }

  function errorMessage(status, data, retryAfter, context) {
    var detail = data && typeof data.detail === 'string' ? data.detail : '';
    if (status === 409 || detail === 'email_taken') {
      return '该邮箱已注册';
    }
    if (status === 401 || detail === 'invalid_credentials' || detail === 'invalid_token') {
      return context === 'me'
        ? '登录状态已失效，请重新登录'
        : '邮箱或密码不正确';
    }
    if (status === 422) {
      return '邮箱格式或密码长度不符合要求';
    }
    if (status === 429 || detail === 'rate_limited') {
      return retryAfter === null
        ? '尝试过于频繁，请稍后再试'
        : '尝试过于频繁，请 ' + retryAfter + ' 秒后重试';
    }
    if (status === 400) {
      return '请求未被接受，请检查输入';
    }
    if (status >= 500) {
      return '服务器暂不可用，请稍后再试';
    }
    return '请求失败（HTTP ' + status + '）';
  }

  async function request(path, options, context) {
    var controller = typeof AbortController === 'function' ? new AbortController() : null;
    var timer = null;
    if (controller) {
      timer = window.setTimeout(function () { controller.abort(); }, REQUEST_TIMEOUT_MS);
    }

    var init = options || {};
    init.credentials = 'same-origin';
    init.headers = Object.assign({
      'Accept': 'application/json'
    }, init.headers || {});
    if (controller) { init.signal = controller.signal; }

    try {
      var response = await fetch(path, init);
      var text = await response.text();
      var data = parseBody(text);
      if (!response.ok) {
        return {
          ok: false,
          status: response.status,
          data: data,
          message: errorMessage(
            response.status,
            data,
            retryAfterSeconds(response),
            context
          )
        };
      }
      return { ok: true, status: response.status, data: data };
    } catch (error) {
      return {
        ok: false,
        status: 0,
        data: null,
        message: error && error.name === 'AbortError'
          ? '请求超时，请稍后再试'
          : '网络异常或服务器暂不可用'
      };
    } finally {
      if (timer !== null) { window.clearTimeout(timer); }
    }
  }

  function authHeaders() {
    return session && session.token
      ? { Authorization: 'Bearer ' + session.token }
      : {};
  }

  async function handleRegister(event) {
    event.preventDefault();
    var email = normalizeEmail(el.registerEmail.value);
    var password = el.registerPassword.value;
    var confirm = el.registerConfirm.value;

    if (!email) {
      setMessage(el.registerStatus, '请输入邮箱', 'error');
      el.registerEmail.focus();
      return;
    }
    if (!isEmail(email)) {
      setMessage(el.registerStatus, '邮箱格式不正确', 'error');
      el.registerEmail.focus();
      return;
    }
    if (password.length < 8) {
      setMessage(el.registerStatus, '密码至少 8 位', 'error');
      el.registerPassword.focus();
      return;
    }
    if (password !== confirm) {
      setMessage(el.registerStatus, '两次输入的密码不一致', 'error');
      el.registerConfirm.focus();
      return;
    }

    setBusy(el.registerSubmit, true);
    setMessage(el.registerStatus, '正在注册…', '');
    var result = await request(API.register, {
      method: 'POST',
      headers: { 'Content-Type': 'application/json; charset=utf-8' },
      body: JSON.stringify({ email: email, password: password })
    }, 'register');
    setBusy(el.registerSubmit, false);

    if (!result.ok) {
      setMessage(el.registerStatus, result.message, 'error');
      el.loginEmail.value = email;
      clearFormSecrets(el.registerForm);
      return;
    }

    clearFormSecrets(el.registerForm);
    el.loginEmail.value = email;
    setMessage(el.registerStatus, '注册成功，请登录', 'success');
    setMessage(el.loginStatus, '账号已创建；本页不会自动登录', '');
    el.loginPassword.focus();
  }

  async function handleLogin(event) {
    event.preventDefault();
    var email = normalizeEmail(el.loginEmail.value);
    var password = el.loginPassword.value;

    if (!email) {
      setMessage(el.loginStatus, '请输入邮箱', 'error');
      el.loginEmail.focus();
      return;
    }
    if (!isEmail(email)) {
      setMessage(el.loginStatus, '邮箱格式不正确', 'error');
      el.loginEmail.focus();
      return;
    }
    if (!password) {
      setMessage(el.loginStatus, '请输入密码', 'error');
      el.loginPassword.focus();
      return;
    }

    setBusy(el.loginSubmit, true);
    setMessage(el.loginStatus, '正在登录…', '');
    var result = await request(API.login, {
      method: 'POST',
      headers: { 'Content-Type': 'application/json; charset=utf-8' },
      body: JSON.stringify({ email: email, password: password })
    }, 'login');
    setBusy(el.loginSubmit, false);
    clearFormSecrets(el.loginForm);

    if (!result.ok) {
      setMessage(el.loginStatus, result.message, 'error');
      return;
    }
    if (!result.data || typeof result.data.access_token !== 'string' || !result.data.access_token) {
      setMessage(el.loginStatus, '服务器未返回登录令牌', 'error');
      return;
    }

    setSession(result.data.access_token, email, result.data.expires_in);
    setMessage(el.sessionStatus, '登录成功，正在读取当前用户…', '');
    await loadCurrentUser();
  }

  async function loadCurrentUser() {
    if (!session) {
      clearSession('登录状态已失效，请重新登录', 'error');
      return;
    }
    if (el.refreshUser) { el.refreshUser.disabled = true; }
    setMessage(el.sessionStatus, '正在读取当前用户…', '');

    var result = await request(API.me, {
      method: 'GET',
      headers: authHeaders()
    }, 'me');

    if (el.refreshUser) { el.refreshUser.disabled = false; }

    if (!result.ok) {
      if (result.status === 401) {
        clearSession(result.message, 'error');
      } else {
        setMessage(el.sessionStatus, result.message, 'error');
      }
      return;
    }

    var user = result.data || {};
    setSession(session.token, session.email, session.expiresInSeconds);
    renderSession(user);
    setMessage(el.sessionStatus, '已读取当前用户信息', 'success');
  }

  function handleLogout() {
    clearSession('已退出登录（仅清除本页内存中的登录态）', 'success');
    setMessage(el.loginStatus, '', '');
    if (el.loginEmail) { el.loginEmail.focus(); }
  }

  function resetForTests() {
    session = null;
    clearUserFields();
    showLoggedOut('', '');
    if (el.registerForm) { el.registerForm.reset(); }
    if (el.loginForm) { el.loginForm.reset(); }
    setMessage(el.registerStatus, '', '');
    setMessage(el.loginStatus, '', '');
    setMessage(el.sessionStatus, '', '');
    setBusy(el.registerSubmit, false);
    setBusy(el.loginSubmit, false);
    if (el.refreshUser) { el.refreshUser.disabled = false; }
  }

  function init() {
    cacheElements();
    if (el.registerForm) { el.registerForm.addEventListener('submit', handleRegister); }
    if (el.loginForm) { el.loginForm.addEventListener('submit', handleLogin); }
    if (el.refreshUser) { el.refreshUser.addEventListener('click', loadCurrentUser); }
    if (el.logout) { el.logout.addEventListener('click', handleLogout); }
    showLoggedOut('', '');

    /* 页面离开时清除内存状态，避免 bfcache 留下 Token。 */
    window.addEventListener('pagehide', function () {
      session = null;
    });
    window.addEventListener('pageshow', function (event) {
      if (event.persisted) {
        clearSession('页面已恢复，请重新登录', 'info');
      }
    });

    if (IS_TEST) {
      window.BookkeeperAccountTest = {
        reset: resetForTests
      };
    }
  }

  if (document.readyState === 'loading') {
    document.addEventListener('DOMContentLoaded', init);
  } else {
    init();
  }
})();
