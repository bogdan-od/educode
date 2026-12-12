<template>
    <div class="poster">
        <img src="@/assets/img/about-page.svg" class="can-darken" alt="">

        <div class="poster-content">
            <h1>Educode</h1>
            <p>Це проект для навчання програмуванню, у якому можна вирішувати задачі та тестувати ваші розв'язки завдань - завдяки нашій підтримці понад 20 мов програмування та їх компіляторів. Якщо ви вчитель, то ви можете отримати доступ до створення задач, написавши на email в нижній частині сайту, тоді вам стануть доступні такі функції як створення задач та перегляд розв'язків учнів, що вирішували вашу задачу.</p>
        </div>
    </div>
</template>

<script scoped>
export default {
    name: "About"
}
</script>

<style lang="scss" scoped>
@import '@/assets/scss/poster.scss';

.poster {
    align-items: center;

    div.poster-content {
        margin-top: 0;
    }
}
</style>