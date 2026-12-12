import axios from 'axios';
import store from './store';
import router from './router';

const apiClient = axios.create({
  baseURL: process.env.VUE_APP_API_URL,
  headers: {
    "Content-Type": "application/json",
    "ngrok-skip-browser-warning": "true",
  },
});

var isTokenRefreshing = false;

apiClient.interceptors.request.use((config) => {
  const token = store.state.accessToken;

  if (isTokenRefreshing) {
    return new Promise((resolve) => {
          const interval = setInterval(() => {
            const newToken = store.state.accessToken;
            if (!isTokenRefreshing && newToken != token) {
              clearInterval(interval);
              if (newToken) {
                config.headers.Authorization = `Bearer ${newToken}`;
              }
              resolve(config);
            }
          }, 100);
        });  
  }

  if (config.url == '/user/auth/refresh-token') {
    isTokenRefreshing = true;
  }

  if (token) {
    config.headers.Authorization = `Bearer ${token}`;
  }

  return config;
}, (error) => {
  return Promise.reject(error);
});

const checkForStandardResponse = (response) => {
  if (!response?.data) {
    return;
  }

  if (response.data['not_auth'] != undefined && response.data['not_auth'] == "1") {
    store.dispatch('logout');
    router.push('/login');
  }
  if (response.data['redirect_to'] != undefined && response.data['redirect_to'] != "") {
    router.push(response.data['redirect_to']);
  }
  if (response.data['del_access_token'] != undefined && response.data['del_access_token'] == "1") {
    store.commit('clearAccessToken');
  }
  if (response.data['del_refresh_token'] != undefined && response.data['del_refresh_token'] == "1") {
    store.commit('clearRefreshToken');
  }
}

apiClient.interceptors.response.use(response => {
  if (response.config && response.config.url === '/user/auth/refresh-token') {
    isTokenRefreshing = false;
  }

  if (!response.data) {
    return response;
  }

  if (response.data['new_access_token']) {
    store.commit('setAccessToken', response.data['new_access_token']);
  }
  if (response.data['new_refresh_token']) {
    store.commit('setRefreshToken', response.data['new_refresh_token']);
  }

  checkForStandardResponse(response);
  
  return response;
}, error => {
  if (error.response && error.response.config && error.response.config.url === '/user/auth/refresh-token') {
    isTokenRefreshing = false;
  }

  if (error.response && error.response.status === 401 && router.currentRoute.value.meta.requireAuth) {
    store.dispatch('logout');
    router.push('/login');
  }

  checkForStandardResponse(error.response);

  return Promise.reject(error);
});


export default apiClient;