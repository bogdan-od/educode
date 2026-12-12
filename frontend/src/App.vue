<script setup>
import { RouterLink, RouterView } from 'vue-router'
</script>

<template>
    <header>
        <div class="logo">
            <img alt="logo" src="@/assets/img/logo.webp" />
            <div class="text">
                <span class="title">Educode</span>
                <span class="description">Програмне забезпечення для навчання</span>
            </div>
        </div>
        <div class="links">
            <!-- Посилання для десктопної версії (при ширині екрана більше 780px) -->
            <Link v-if="screenWidth > 780" to="/" :active="current_path == '/'">Головна</Link>
            <Link v-if="screenWidth > 780" to="/about" :active="current_path == '/about'">Про нас</Link>
            
            <button class="toggle" :class="{'opened': navOpened}" @click="toggleNav">
                <div class="wrapper">
                    <span></span>
                    <span></span>
                    <span></span>
                </div>
            </button>
        </div>
        <nav :class="{'opened': navOpened}">
            <span class="nav-title">Educode</span>
            <div>
                <LinkBtn v-if="screenWidth <= 780" to="/" anim="bg-scale"><i class="fa fa-home"></i> Головна</LinkBtn>
                <LinkBtn v-if="screenWidth <= 780" to="/about" anim="bg-scale"><i class="fa-regular fa-address-card"></i> Про нас</LinkBtn>
                
                <LinkBtn v-if="authorized" to="/user" anim="bg-scale"><i class="fa fa-user"></i> Особистий кабінет</LinkBtn>
                <LinkBtn v-if="authorized" to="/notifications" anim="bg-scale"><i class="fa fa-bell"></i> Повідомлення</LinkBtn>
                <LinkBtn v-if="authorized" to="/my-homework" anim="bg-scale"><i class="fa-solid fa-book"></i> Мої домашні завдання</LinkBtn>
                <LinkBtn v-if="authorized" to="/my-nodes-groups" anim="bg-scale"><i class="fa-solid fa-folder-tree"></i> Мої вузли та групи</LinkBtn>
                <LinkBtn v-if="authorized && userHasPermission('CREATE_PUZZLES')" to="/add/puzzle" anim="bg-scale"><i class="fa fa-puzzle-piece"></i> Додати задачу</LinkBtn>
                <LinkBtn v-if="authorized && userHasPermission('CREATE_PUZZLES')" to="/create/checker" anim="bg-scale"><i class="fa-solid fa-microchip"></i> Створити checker</LinkBtn>
                
                <LinkBtn v-if="!authorized" to="/login" anim="bg-scale"><i class="fa fa-sign-in"></i> Увійти</LinkBtn>
                <LinkBtn v-if="!authorized" to="/register" anim="bg-scale"><i class="fa fa-user-plus"></i> Зареєструватися</LinkBtn>
                
                <LinkBtn to="/leaderboard" anim="bg-scale"><i class="fa-solid fa-medal"></i> Таблиця лідерів</LinkBtn>
                <LinkBtn to="/puzzles" anim="bg-scale"><i class="fa-solid fa-puzzle-piece"></i> Задачі</LinkBtn>
                <LinkBtn to="/nodes" anim="bg-scale"><i class="fa-solid fa-sitemap"></i> Навігатор</LinkBtn>
                <LinkBtn to="/join" anim="bg-scale"><i class="fa-solid fa-link"></i> Ввести код запрошення</LinkBtn>
            </div>
        </nav>
        <button class="toggle-theme" @click="toggleTheme">
            <div class="content" :style="`--pos: ${toggleThemePos}`">
                <i class="fa-solid fa-sun"></i>
                <i class="fa-solid fa-moon"></i>
                <i class="fa-solid fa-tablet-screen-button"></i>
            </div>
        </button>

        <RouterLink to="/notifications" class="notifications-link" :class="{'visible': notificationsTotal > 0, 'dark': binaryTheme == 'dark'}" :title="`Повідомлення. Інформативні: ${notifications.countInfo}, Застережливі: ${notifications.countWarn}, Критичні: ${notifications.countCritical}`">
            <div class="content">
                <div class="notifications-round">{{ notificationsTotal > 0 ? notificationsTotal : '' }}</div>
                <i class="fa-solid fa-bell"></i>
            </div>
        </RouterLink>
    </header>

    <div class="black-background" :class="{'visible': navOpened}" @click="toggleNav"></div>

    <Preloader v-if="isLoading" fullScreen="true" />

    <div class="messages">
        <div v-for="(message, i) in getMessages" :key="i" class="message" :class="{'success': message.type == 'success', 'error': message.type == 'error'}" :style="`--i: ${i}`">
            <div class="wrapper">
                <span class="text">{{ message.message }}</span>
                <button @click="deleteMessage(i)" class="close"><i class="fa-regular fa-circle-xmark"></i></button>
            </div>
        </div>
    </div>

    <main>
        <RouterView :showPreloader="showPreloader" :closePreloader="closePreloader" />
    </main>

    <footer>
        <div class="cols">
            <div class="col">
                <h3>Контакти</h3>
                <p>З питань дозволу додавання задач писати на:</p>
                <Link href="mailto:bogdan040275@ukr.net" :line="true"><i class="fa-regular fa-envelope"></i> bogdan040275@ukr.net</Link>
            </div>
            <div class="col">
                <h3>Про нас</h3>
                <p>Це проект для навчання програмуванню, у якому можна вирішувати задачі та тестувати ваші розв'язки.</p>
            </div>
            <div class="col">
                <h3>Посилання</h3>
                <Link to="/puzzles">Задачі з програмування</Link>
            </div>
        </div>
        <p>© Всі права захищені 2025</p>
        <p>Part of the images and graphics on this site were created using resources from <a rel="nofollow" href="https://www.freepik.com" target="_blank">Freepik</a>.</p>
    </footer>

    <Modal 
        v-model:visible="modalInfo.visible"
        :type="modalInfo.type" 
        :title="modalInfo.title"
        :text="modalInfo.text"
        :confirm-button-text="modalInfo.confirmButtonText"
        :cancel-button-text="modalInfo.cancelButtonText"
        :show-cancel-button="modalInfo.showCancelButton"
        :show-close-button="modalInfo.showCloseButton"
        :close-on-backdrop="modalInfo.closeOnBackdrop"
        @confirm="modalInfo.confirm"
        @close="modalInfo.close"
        @cancel="modalInfo.cancel"
    />
</template>

<script>
    import LinkBtn from '@/components/LinkBtn.vue';
    import Link from '@/components/Link.vue';
    import Preloader from '@/components/Preloader.vue';
    import { mapState, mapGetters, mapMutations, mapActions } from 'vuex';
    import apiClient from './axios';
    import store from './store';
    import Detect from 'detect.js';
    import Modal from './components/Modal.vue';
    import { hasGlobalPermission } from '@/services/permissionService.js';

    export default {
        components: {
            LinkBtn,
            Link,
            Preloader,
            Modal,
        },
        data() {
            return {
                current_path: this.$route.path,
                isLoading: false,
                navOpened: false,
                toggleThemePos: 0,
                authorized: false,
                userRoles: [],
                screenWidth: 1920,
                notifications: {
                    countInfo: 0,
                    countWarn: 0,
                    countCritical: 0
                },
                modalInfo: {
                    visible: false,
                    type: 'info',
                    title: "",
                    text: "",
                    confirmButtonText: 'OK',
                    cancelButtonText: 'Скасувати',
                    showCancelButton: false,
                    showCloseButton: true,
                    closeOnBackdrop: true,
                    confirm: () => {},
                    close: () => {},
                    cancel: () => {},
                    id: null,
                }
            };
        },
        computed: {
            ...mapGetters(['getAccessToken', 'getTheme', 'isAuthenticated', 'getMessages', 'getUserPermissions', 'getModals', 'getCurrentModal']),
            binaryTheme() {
                var theme = 'light';

                if (this.toggleThemePos == -1) {
                    theme = 'dark';
                } else if (this.toggleThemePos == -2 && window.matchMedia) {
                    theme = window.matchMedia("(prefers-color-scheme: dark)").matches ? 'dark' : 'light';
                }

                return theme;
            },
            notificationsTotal() {
                const n = this.notifications;
                return (n.countInfo || 0) + (n.countWarn || 0) + (n.countCritical || 0);
            }
        },
        watch: {
            getAccessToken(newToken) {
                this.updateAuth();
            },
            '$route'(to, from) {
                this.current_path = to.path;
                this.updateAuth();
                this.navOpened = false;
            },
            getUserPermissions(newRoles) {
                this.userRoles = newRoles;
            },
            getCurrentModal(newModal) {
                if (newModal == null) {
                    this.modalInfo.visible = false;
                    return;
                }

                const deleteModal = () => {
                    this.removeModal(newModal.id);
                };

                const oldConfirm = newModal.confirm;
                const oldCancel = newModal.cancel;
                const oldClose = newModal.close;

                newModal.confirm = function(...args) {
                    deleteModal();
                    if (typeof oldConfirm === 'function') return oldConfirm.apply(this, args);
                };
                newModal.cancel = function(...args) {
                    deleteModal();
                    if (typeof oldCancel === 'function') return oldCancel.apply(this, args);
                };
                newModal.close = function(...args) {
                    deleteModal();
                    if (typeof oldClose === 'function') return oldClose.apply(this, args);
                };

                this.modalInfo = { ...this.modalInfo, ...newModal };

                this.modalInfo.visible = true;
            }
        },
        methods: {
            ...mapActions(['setTheme', 'clearExpiredMessages', 'addSuccessMessage', 'addErrorMessage', 'removeModal']),
            
            updateAuth() {
                this.authorized = this.isAuthenticated;
            },
            closePreloader() {
                this.isLoading = false;
            },
            showPreloader() {
                this.isLoading = true;
            },
            toggleNav() {
                this.navOpened = !this.navOpened;
            },
            toggleTheme() {
                if (this.toggleThemePos <= -2)
                    this.toggleThemePos = 0;
                else 
                    this.toggleThemePos -= 1;

                this.updateThemeInfo();
            },
            userHasRole(role) {
                return this.userRoles.find(el => el == role) != undefined;
            },
            userHasPermission(permission) {
                return hasGlobalPermission(permission);
            },
            updateThemeInfo() {
                var theme = 'light';

                if (this.toggleThemePos == -1) {
                    theme = 'dark';
                }
                else if (this.toggleThemePos == -2 && window.matchMedia) {
                    theme = window.matchMedia("(prefers-color-scheme: dark)").matches ? 'dark' : 'light';
                }
                    
                document.body.classList.remove('dark');
                document.body.classList.remove('light');
                document.body.classList.add(theme);
                this.setTheme(this.toggleThemePos == -1 ? 'dark' : this.toggleThemePos == -2 && window.matchMedia ? 'auto' : 'light');
            },
            deleteMessage(i) {
                store.state.messages = store.state.messages.filter((message, index) => index != i);
            },
            async refreshToken() {
                const self = this;
                const accessTokenExpiry = store.getters.getAccessTokenExpiry;
                const currentTime = new Date().getTime();

                if (accessTokenExpiry && currentTime + 60 * 10 * 1000 > accessTokenExpiry) {
                    const detector = Detect.parse(window.navigator.userAgent);
                    await apiClient.post('/user/auth/refresh-token', {
                        refreshToken: store.state.refreshToken,
                        accessToken: store.state.accessToken,
                        deviceName: `${detector.os.name} - ${detector.browser.name}`
                    })
                    .then(response => {
                        store.dispatch('login', {
                            accessToken: response.data['access_token'],
                            refreshToken: response.data['refresh_token'],
                        });
                        
                        self.updateAuth();
                    })
                    .catch(err => {
                        self.updateAuth();
                    });
                }
            },
            async pullNotifications() {
                if (!this.authorized)
                    return;
                
                const self = this;
                await apiClient.get('/notifications/pull').then(response => {
                    if (response.data) {
                        self.notifications.countInfo = response.data['countInfo'];
                        self.notifications.countWarn = response.data['countWarn'];
                        self.notifications.countCritical = response.data['countCritical'];
                    }
                }).catch(err => {
                    console.error(err);                    
                });
            }
        },
        created() {
            this.toggleThemePos = this.getTheme == 'dark' ? -1 : this.getTheme == 'auto' ? -2 : 0;
            this.updateAuth();
            this.updateThemeInfo();
        },
        mounted() {
            const self = this;

            this.screenWidth = window.innerWidth;
            window.addEventListener('resize', () => {
                self.screenWidth = window.innerWidth;
            });

            this.userRoles = store.getters.getUserPermissions;
            
            this.refreshToken();
            setInterval(this.refreshToken, 600000); // 10 хвилин

            this.pullNotifications();
            setInterval(this.pullNotifications, 30000);

            setInterval(() => {
                self.clearExpiredMessages();
            }, 200);       
        }
    };
</script>

<style lang="scss" src="@/assets/scss/main.scss"></style>

<style lang="scss">
    @import '@/assets/scss/variables.scss';
    @import '@/assets/scss/mixins.scss';

    main {
        width: 100vw;
        padding: 50px 10%;

        @media (max-width: 1200px) {
            padding: 50px 5%;
        }

        @media (max-width: 400px) {
            padding: 50px 2.5%;
        }

        @media (max-width: 340px) {
            padding: 50px 1%;
        }
    }

    header {
        @include display-flex($justify-content: space-between);
        width: 100%;
        padding: 20px 10%;
        box-shadow: var(--weak-box-shadow);
        border-bottom-left-radius: 10px;
        border-bottom-right-radius: 10px;

        .logo {
            @include display-flex($justify-content: space-between);

            img {
                height: 70px;
            }

            div.text {
                @include display-flex($align-items: flex-start, $flex-direction: column);
                margin-left: 15px;

                span.title {
                    font-size: 32px;
                    font-weight: 600;
                    color: var(--text-color);
                    font-family: $secondary-font;
                }

                span.description {
                    font-size: 14px;
                    font-weight: 400;
                    color: var(--text-color);
                    margin-top: -10px;
                }
            }

            @media (max-width: 1300px) {
                margin-left: -80px;
            }
            @media (max-width: 1000px) {
                margin-left: -70px;
            }
            @media (max-width: 780px) {
                margin-left: -50px;
            }
            @media (max-width: 580px) {
                margin-left: -35px;
            }
            @media (max-width: 500px) {
                .description {
                    max-width: 180px;
                }
            }
            @media (max-width: 400px) {
                img {
                    height: 50px;
                }
                div.text {
                    span.title {
                        font-size: 24px;
                    }
                    span.description {
                        font-size: 12px;
                    }
                }
            }
            @media (max-width: 350px) {
                .description {
                    max-width: 150px;
                }
            }
        }

        div.links {
            @include display-flex($justify-content: space-between);
            width: 50%;
            max-width: 300px;

            @media (max-width: 780px) {
                justify-content: end;
                width: min-content;
            }
            @media (max-width: 700px) {
                margin-right: 10px;
            }
            @media (max-width: 580px) {
                margin-right: 20px;
            }
        }

        .toggle {
            position: relative;
            width: 40px;
            height: 40px;
            border: 0;
            background-color: #ffffff4f;
            border: 1.5px solid var(--text-color);
            border-radius: 3px;
            padding: 5px;
            cursor: pointer;

            .wrapper {
                @include display-flex($justify-content: space-between, $flex-direction: column, $flex-wrap: nowrap);
                transition: all 0.2s ease-in-out;
                height: 100%;
                width: 100%;

                span {
                    display: block;
                    width: 100%;
                    height: 5px;
                    background-color: var(--text-color);
                    transition: all 0.2s ease-in-out;
                }
            }

            &.opened {
                .wrapper {
                    transform: rotate(360deg);

                    span:nth-child(1) {
                        transform: translateY(11px) rotate(45deg);
                    }
                    span:nth-child(2) {
                        opacity: 0;
                    }
                    span:nth-child(3) {
                        transform: translateY(-11px) rotate(-45deg);
                    }
                }
            }
        }

        nav {
            position: absolute;
            @include display-flex($flex-direction: column, $justify-content: start);
            flex-wrap: nowrap;
            height: 100vh;
            position: fixed;
            top: 0;
            background-color: var(--main-color);
            padding: 20px;
            z-index: 100002;
            box-sizing: border-box;
            transition: all 0.3s ease-in-out;
            box-shadow: var(--strong-box-shadow);
            width: 300px;
            left: -100%;
            overflow-y: auto;
            -ms-overflow-style: none;
            scrollbar-width: none;

            &::-webkit-scrollbar {
                width: 0;
                height: 0;
            }

            > div {
                @include display-flex($flex-direction: column, $justify-content: start);
            }

            > div > * {
                width: 100%;
                text-align: center;
            }

            > div > *:not(:last-child) {
                margin-bottom: 20px;
            }

            > span.nav-title {
                font-size: 2em;
                font-weight: 700;
                align-self: flex-start;
                text-align: left;
                margin-bottom: 35px;
                user-select: none;
            }

            &.opened {
                left: 0;
            }
        }

        .toggle-theme {
            position: absolute;
            right: 50px;
            top: 35px;
            width: 40px;
            height: 40px;
            background-color: var(--main-color);
            border: 1.5px solid var(--text-color);
            overflow: hidden;
            cursor: pointer;
            border-radius: 3px;

            .content {
                width: max-content;
                transition: all 0.2s ease-in-out;
                transform: translateX(calc(var(--pos) * 40px));

                i {
                    font-size: 20px;
                    width: 40px;
                }
            }

            @media (max-width: 1120px) {
                right: 20px;
            }
            @media (max-width: 500px) {
                right: 12px;
                top: 37px;
            }
            @media (max-width: 400px) {
                top: 27px;
            }
            @media (max-width: 350px) {
                top: 37px;
            }
        }
    }

    .black-background {
        background-color: rgba(0, 0, 0, 0.432);
        width: 100vw;
        height: 100vh;
        z-index: 100001;
        position: fixed;
        top: 0;
        left: 0;
        visibility: hidden;
        opacity: 0;
        transition: all 0.3s ease-in-out 0.0005s;

        &.visible {
            opacity: 1;
            visibility: visible;
            transition-delay: 0ms;
        }
    }

    .messages {
        position: fixed;
        top: 120px;
        right: 50px;
        z-index: 100000000;

        .message {
            max-width: 330px;
            min-width: 200px;
            padding: 10px;
            background-color: var(--main-color);
            border-radius: 3px;
            border: 1px solid var(--secondary-color);
            font-size: 0.9em;
            font-family: $form-font;
            padding-right: 45px;

            &:not(:last-child) {
                margin-bottom: 10px;
            }

            &.success {
                background-color: #5fca996b;
                border: 1px solid #a3cfbb;
            }

            &.error {
                background-color: #c634415e;
                border: 1px solid #f1aeb5;
            }

            .wrapper {  
                position: relative;
                width: 100%;
                height: 100%;

                .close {
                    position: absolute;
                    right: -35px;
                    background-color: transparent;
                    cursor: pointer;
                    border: 0;
                    padding: 2px;

                    i {
                        font-size: 24px;
                        transition: all 0.2s ease-in-out;

                        &:hover {
                            transform: rotate(180deg);
                        }
                    }
                }
            }
        }
    }

    .notifications-link {
        position: absolute;
        width: 40px;
        height: 40px;
        background-color: var(--main-color);
        border: 1.5px solid var(--secondary-color);
        cursor: pointer;
        border-radius: 3px;
        display: none;

        top: 130px;
        left: 0;
        border-top-left-radius: 0;
        border-bottom-left-radius: 0;

        &.visible {
            display: block;
        }

        .content {
            width: 100%;
            height: 100%;
            display: flex;
            justify-content: center;
            align-items: center;

            .notifications-round {
                position: absolute;
                width: 23px;
                height: 23px;
                display: flex;
                justify-content: center;
                align-items: center;
                font-family: $form-font;
                border-radius: 50%;
                font-weight: bold;
                color: var(--secondary-color);
                background-color: var(--main-color);
                border: 1.5px solid var(--text-color);
                top: 0;
                right: 0;
                transform: translate(50%, -50%);
            }
        }
    }

    footer {
        position: relative;
        min-height: 300px;
        width: 100%;
        padding: 40px 10%;
        background-color: var(--main-color);
        border-top: 1px solid var(--text-color);

        > p:first-of-type {
            margin-top: 35px;
        }

        > p, > p > * {
            font-size: 14px;
        }

        .cols {
            @include display-flex($justify-content: space-between, $align-items: flex-start);
            width: 100%;
            height: 80%;
            gap: 30px;

            .col {
                width: 30%;
                min-width: 260px;
            }
        }
    }
</style>