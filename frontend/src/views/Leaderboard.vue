<template>
    <h1><i class="fa-solid fa-medal"></i> Таблиця лідерів</h1>
    <hr>
    <div class="users">
        <Preloader v-if="isLoading" />
        <div v-for="(user, i) in users" :key="i" class="user" :class="{ 'currentUser': user.login == currentUser }">
            <div>
                <span class="place">{{ i + 1 }}</span>
                <i class="fa-solid fa-user"></i>
                <Link :to="`/user/${user.login}`" line="true">@{{ user.login }}</Link>
            </div>
            <div>
                <i class="fa-solid fa-star"></i>
                <span>{{ user.rating }}</span>
            </div>
        </div>
    </div>
</template>

<style lang="scss" scoped>
@import '@/assets/scss/mixins.scss';

h1 {
    i {
        font-size: 24px;
        margin-right: 10px;
    }
}

.users {
    @include display-flex($flex-direction: column, $justify-content: start);
    position: relative;
    min-height: 500px;

    .user {
        @include display-flex($justify-content: space-between);
        padding: 10px 20px;
        width: 100%;

        &.currentUser {
            background-color: #5fca996b;
        }
        
        &:not(:last-of-type) {
            border-bottom: 1px solid var(--weak-color);
        }

        > * {
            display: flex;
            gap: 10px;
        }

        > div i {
            position: relative;
            top: 5px;
            height: min-content;
        }

        > div:nth-child(1) {
            i {
                font-size: 24px;
            }
        }

        > div:nth-child(2) {
            i {
                font-size: 18px;
            }
        }
    }
}
</style>

<script scoped>
import Link from '@/components/Link.vue';
import apiClient from '../axios';
import store from '../store';
import Preloader from '@/components/Preloader.vue';

export default {
    name: 'Leaderboard',
    components: {
        Link,
        Preloader,
    },
    data() {
        return {
            users: [],
            currentUser: '',
            isLoading: true,
        }
    },
    mounted() {
        this.getUsers();
        this.currentUser = store.getters.getCurrentUsername;
    },
    methods: {
        async getUsers() {
            await apiClient.get('/user/leaderboard')
                .then((response) => {
                    this.users = response.data;
                    this.isLoading = false;
                })
                .catch((error) => {
                    console.log(error);
                })
        }
    }
}
</script>