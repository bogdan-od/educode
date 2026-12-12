<template>
    <div class="preloader" :class="{'full-screen': fullScreen, 'dark-theme': this.$store.getters.getThemeMode == 'dark'}" :style="`--bg: ${bg}; --preloader-height: ${height}; --preloader-width: ${width}`">
        <img :src="img" alt="Loading...">
    </div>
</template>

<style lang="scss" scoped>
.preloader {
    display: flex;
    justify-content: center;
    align-items: center;
    height: var(--preloader-height);
    width: var(--preloader-width);
    max-width: 100vw;
    max-height: 100vh;
    background-color: var(--bg);
    top: 0;
    left: 0;
    z-index: 10000;
    position: relative;

    &.full-screen {
        position: fixed;
        height: 100vh;
        width: 100vw;
    }
    
    img {
        min-height: 30%;
        min-width: 30%;
        object-fit: contain;
        max-height: 240px;
        max-width: 240px;
    }

    &.dark-theme img {
        filter: invert(100%);
    }
}
</style>

<script scoped>
import store from '../store';

export default {
    name: "Preloader",
    props: {
        fullScreen: {type: Boolean, required: false, default: false},
        size: {type: String, required: false, default: "big"},
        bg: {type: String, required: false, default: "var(--main-color)"},
        width: {type: String, required: false, default: "100%"},
        height: {type: String, required: false, default: "100%"}
    },
    data() {
        return {
            img: require("@/assets/img/preloader_" + this.size + ".svg")
        }
    }
}
</script>