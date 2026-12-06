package com.wearbrowser.app.browser

import org.json.JSONObject

/**
 * ブラウザ内のログインフォームやテキスト欄へ安全に値を注入する JavaScript ビルダー。
 */
object CredentialFiller {

    /**
     * ユーザー名とパスワードを入力欄へ注入する JavaScript を生成する。
     */
    fun buildFillCredentialsJs(
        username: String,
        password: String,
        autoSubmit: Boolean = false
    ): String {
        val safeUser = JSONObject.quote(username)
        val safePass = JSONObject.quote(password)
        val submitFlag = if (autoSubmit) "true" else "false"
        return """
            (function() {
                var userVal = $safeUser;
                var passVal = $safePass;
                var shouldSubmit = $submitFlag;

                function setNativeValue(el, value) {
                    if (!el) return false;
                    var proto = el.tagName === 'TEXTAREA'
                        ? window.HTMLTextAreaElement.prototype
                        : window.HTMLInputElement.prototype;
                    var descriptor = Object.getOwnPropertyDescriptor(proto, 'value');
                    if (descriptor && descriptor.set) {
                        descriptor.set.call(el, value);
                    } else {
                        el.value = value;
                    }
                    el.dispatchEvent(new Event('input', { bubbles: true }));
                    el.dispatchEvent(new Event('change', { bubbles: true }));
                    return true;
                }

                function isVisible(el) {
                    if (!el) return false;
                    var style = window.getComputedStyle(el);
                    return style.display !== 'none' && style.visibility !== 'hidden' && el.offsetParent !== null;
                }

                var passInputs = Array.from(document.querySelectorAll('input[type="password"]')).filter(isVisible);
                var passInput = passInputs.length > 0 ? passInputs[0] : document.querySelector('input[type="password"]');

                var userSelectors = [
                    'input[autocomplete="username"]',
                    'input[type="email"]',
                    'input[name*="user" i]',
                    'input[name*="email" i]',
                    'input[name*="login" i]',
                    'input[id*="user" i]',
                    'input[id*="email" i]',
                    'input[type="text"]'
                ];

                var userInput = null;
                var searchScope = (passInput && passInput.form) ? passInput.form : document;
                for (var i = 0; i < userSelectors.length; i++) {
                    var candidates = Array.from(searchScope.querySelectorAll(userSelectors[i])).filter(isVisible);
                    if (candidates.length > 0) {
                        userInput = candidates[0];
                        break;
                    }
                }
                if (!userInput && searchScope !== document) {
                    for (var j = 0; j < userSelectors.length; j++) {
                        var docCandidates = Array.from(document.querySelectorAll(userSelectors[j])).filter(isVisible);
                        if (docCandidates.length > 0) {
                            userInput = docCandidates[0];
                            break;
                        }
                    }
                }

                var filledUser = false;
                var filledPass = false;
                if (userInput && userVal) {
                    filledUser = setNativeValue(userInput, userVal);
                }
                if (passInput && passVal) {
                    filledPass = setNativeValue(passInput, passVal);
                }

                if (shouldSubmit && (filledPass || filledUser)) {
                    var form = (passInput && passInput.form) || (userInput && userInput.form);
                    if (form) {
                        var submitBtn = form.querySelector('button[type="submit"], input[type="submit"], button:not([type])');
                        if (submitBtn) {
                            submitBtn.click();
                        } else if (typeof form.requestSubmit === 'function') {
                            form.requestSubmit();
                        } else {
                            form.submit();
                        }
                    }
                }
                return JSON.stringify({ user: filledUser, pass: filledPass });
            })();
        """.trimIndent()
    }

    /**
     * フォーカス中の入力欄または可視の検索・テキスト欄に文字列を注入する JavaScript を生成する。
     */
    fun buildSendTextJs(text: String): String {
        val safeText = JSONObject.quote(text)
        return """
            (function() {
                var val = $safeText;
                function setNativeValue(el, value) {
                    if (!el) return false;
                    if (el.isContentEditable) {
                        el.textContent = value;
                        el.dispatchEvent(new Event('input', { bubbles: true }));
                        return true;
                    }
                    var proto = el.tagName === 'TEXTAREA'
                        ? window.HTMLTextAreaElement.prototype
                        : window.HTMLInputElement.prototype;
                    var descriptor = Object.getOwnPropertyDescriptor(proto, 'value');
                    if (descriptor && descriptor.set) {
                        descriptor.set.call(el, value);
                    } else {
                        el.value = value;
                    }
                    el.dispatchEvent(new Event('input', { bubbles: true }));
                    el.dispatchEvent(new Event('change', { bubbles: true }));
                    return true;
                }
                var active = document.activeElement;
                if (active && (active.tagName === 'INPUT' || active.tagName === 'TEXTAREA' || active.isContentEditable)) {
                    return setNativeValue(active, val);
                }
                var fallback = document.querySelector('input[type="search"], input[type="text"], input:not([type]), textarea');
                return setNativeValue(fallback, val);
            })();
        """.trimIndent()
    }

    /**
     * JavaScript コードを GeckoSession.loadUri 用の javascript: URI に変換する。
     */
    fun toJavascriptUri(js: String): String {
        val singleLine = js.replace("\r", " ").replace("\n", " ").trim()
        return "javascript:${singleLine};void(0);"
    }
}
