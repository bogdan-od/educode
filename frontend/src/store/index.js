import Vuex from 'vuex';
import * as jose from 'jose'

export default new Vuex.Store({
  state: {
    accessToken: localStorage.getItem('access_token') || '',
    refreshToken: localStorage.getItem('refresh_token') || '',
    messages: [],
    theme: localStorage.getItem('theme') || 'light',
    staticResources: {},
    modals: []
  },
  mutations: {
    setAccessToken(state, token) {
      state.accessToken = token;
      localStorage.setItem('access_token', token);
    },
    clearAccessToken(state) {
      state.accessToken = null;
      localStorage.removeItem('access_token');
    },
    setRefreshToken(state, token) {
      state.refreshToken = token;
      localStorage.setItem('refresh_token', token);
    },
    clearRefreshToken(state) {
      state.refreshToken = null;
      localStorage.removeItem('refresh_token');
    },
    addSuccessMessage(state, message) {
      state.messages.push({
        type: 'success',
        message: message,
        until: new Date().getTime() + 10000,
      });
    },
    clearSuccessMessage(state) {
      state.messages = state.messages.filter(message => message.type !== 'success');
    },
    addErrorMessage(state, message) {
      state.messages.push({
        type: 'error',
        message: message,
        until: new Date().getTime() + 10000,
      });
    },
    clearErrorMessage(state) {
      state.messages = state.messages.filter(message => message.type !== 'error');
    },
    clearExpiredMessages(state) {
      state.messages = state.messages.filter(message => message.until > new Date().getTime());
    },
    setTheme(state, theme) {
      state.theme = theme;
      localStorage.setItem('theme', theme);
    },
    clearTheme(state) {
      state.theme = null;
      localStorage.removeItem('theme');
    },
    setStaticResource(state, { key, value }) {
      state.staticResources = {...state.staticResources, [key]: value};
    },
    addModal(state, modalInfo) {
      state.modals.push(modalInfo);
    },
    removeModal(state, id) {
      state.modals = state.modals.filter(modal => modal.id != id);
    }
  },
  actions: {
    login({ commit }, payload) {
      try {
        const { accessToken, refreshToken } = payload;

        if (!accessToken || !refreshToken) {
          console.error('Invalid login payload: ', payload);
          return;
        }

        commit('setAccessToken', accessToken);
        commit('setRefreshToken', refreshToken);
      } catch (error) {
        console.error('Login error:', error);
      }
    },
    logout({ commit, getters }) {
      const username = getters.getCurrentUsername;
      commit('clearAccessToken');
      commit('clearRefreshToken');
      if (!username) return;
      const draftPrefix = `puzzle-${username}-`;
      Object.keys(localStorage)
        .filter(key => key.startsWith(draftPrefix) && /^\d+$/.test(key.slice(draftPrefix.length)))
        .forEach(key => localStorage.removeItem(key));
    },
    setTheme({ commit }, theme) {
      commit('setTheme', theme);
    },
    addSuccessMessage({ commit }, message) {
      commit('addSuccessMessage', message);
    },
    addErrorMessage({ commit }, message) {
      commit('addErrorMessage', message);
    },
    clearSuccessMessage({ commit }) {
      commit('clearSuccessMessage');
    },
    clearErrorMessage({ commit }) {
      commit('clearErrorMessage');
    },
    clearExpiredMessages({ commit }) {
      commit('clearExpiredMessages');
    },
    clearAccessToken({ commit }) {
      commit('clearAccessToken');
    },
    clearRefreshToken({ commit }) {
      commit('clearRefreshToken');
    },
    
    showInfoModal({ commit }, { title, message, confirm = () => {}, cancel = () => {}, close = () => {} }) {
      commit('addModal', {
          id: Math.random().toString(36),
          type: 'info',
          title: title,
          text: message,
          showCancelButton: false,
          confirm: confirm,
          cancel: cancel,
          close: close,
      });
    },
    showSuccessModal({ commit }, { title, message, confirm = () => {}, cancel = () => {}, close = () => {} }) {
      commit('addModal', {
          id: Math.random().toString(36),
          type: 'success',
          title: title,
          text: message,
          showCancelButton: false,
          confirm: confirm,
          cancel: cancel,
          close: close,
      });
    },
    showErrorModal({ commit }, { title, message, confirm = () => {}, cancel = () => {}, close = () => {} }) {
      commit('addModal', {
          id: Math.random().toString(36),
          type: 'error',
          title: title,
          text: message,
          showCancelButton: false,
          confirm: confirm,
          cancel: cancel,
          close: close,
      });
    },
    showWarningModal({ commit }, { title, message, confirm = () => {}, cancel = () => {}, close = () => {} }) {
      commit('addModal', {
          id: Math.random().toString(36),
          type: 'warning',
          title: title,
          text: message,
          showCancelButton: false,
          confirm: confirm,
          cancel: cancel,
          close: close,
      });
    },
    showQuestionModal({ commit }, { title, message, confirm = () => {}, cancel = () => {}, close = () => {} }) {
      commit('addModal', {
          id: Math.random().toString(36),
          type: 'question',
          title: title,
          text: message,
          showCancelButton: true,
          confirm: confirm,
          cancel: cancel,
          close: close,
      });
    },
    removeModal({ commit }, id) {
      commit('removeModal', id);
    }
  },
  getters: {
    isAuthenticated(state) {
      if (state.accessToken == null || state.accessToken === '')
        return false;

      return !!state.accessToken;
    },
    getAccessToken(state) {
      return state.accessToken;
    },
    getRefreshToken(state) {
      return state.refreshToken;
    },
    getTheme(state) {
      return state.theme;
    },
    getThemeMode(state) {
      return state.theme === 'light' ? 'light' : state.theme === 'dark' ? 'dark' : window.matchMedia("(prefers-color-scheme: dark)").matches ? 'dark' : 'light';
    },
    getMessages(state) {
      return state.messages;
    },
    getTokenClaims(state) {
      try {
        const claims = jose.decodeJwt(state.accessToken);
        return claims ? claims : null;
      } catch (error) {
        return null;
      }
    },
    getCurrentUsername(state, getters) {
      const claims = getters.getTokenClaims;
      return claims ? claims.username : null;
    },
    getCurrentUserId(state, getters) {
      const claims = getters.getTokenClaims;
      return claims ? claims.id : null;
    },
    getAccessTokenExpiry(state, getters) {
      const claims = getters.getTokenClaims;
      return claims ? claims.exp * 1000 : null;
    },
    getUserPermissions(state, getters) {
      const claims = getters.getTokenClaims;
      return claims ? claims.permissions : [];
    },
    defaultCodeExamples(state) {
      return state.staticResources["defaultCodeExamples"];
    },
    programmingLanguages(state) {
      return state.staticResources["programmingLanguages"];
    },
    checkerLanguages(state) {
      return state.staticResources["checkerLanguages"];
    },
    getModals(state) {
      return state.modals;
    },
    getCurrentModal(state) {
      return state.modals[0];
    }
  }
});
