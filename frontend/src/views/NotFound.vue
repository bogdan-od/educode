<template>
    <div class="not-found" :style="`--main-paddings: ${mainPaddingsVertical}px ${mainPaddingsHorizontal}px;`">
        <h1>
            <span style="--i:0">4</span><span style="--i:1">0</span><span style="--i:2">4</span>
        </h1>
        <PrintingText text="Сторінка не знайдена"></PrintingText>
        <div class="height"></div>
        <LinkBtn to="/" img="waves1.svg" anim="bg-scale center-s" bold="true">На головну</LinkBtn>
    </div>
</template>

<script scoped>
import PrintingText from '@/components/PrintingText.vue';
import LinkBtn from '../components/LinkBtn.vue';

export default {
    name: "NotFound",
    components: {
        PrintingText,
        LinkBtn,
    },
    data() {
        return {
            mainPaddingsVertical: 0,
            mainPaddingsHorizontal: 0,
        }
    },
    mounted() {
        this.mainPaddingsHorizontal = -1 * Number(getComputedStyle(document.querySelector('main')).paddingLeft.replace('px', ''));
        this.mainPaddingsVertical = -1 * Number(getComputedStyle(document.querySelector('main')).paddingTop.replace('px', ''));

        window.addEventListener('resize', () => {
            this.mainPaddingsHorizontal = -1 * Number(getComputedStyle(document.querySelector('main')).paddingLeft.replace('px', ''));
            this.mainPaddingsVertical = -1 * Number(getComputedStyle(document.querySelector('main')).paddingTop.replace('px', ''));
        });
    }
}
</script>

<style lang="scss" scoped>
@import url('https://fonts.googleapis.com/css2?family=Rubik+Spray+Paint&display=swap');
@import '@/assets/scss/mixins.scss';

.not-found {
    @include display-flex($flex-direction: column);
    padding: 100px 0;
    background: linear-gradient(45deg, #60d37d54, #9fad524d);
    width: 100vw;
    margin: var(--main-paddings);
    min-height: calc(100vh - 300px);
    
    h1 {
        position: relative;
        text-align: center;
        font-size: 260px;
        height: 75px;
        top: -185px;

        span {
            font-family: 'Rubik Spray Paint', cursive;
            display: inline-block;
            font-size: 100px;
            position: relative;
            animation: animation-numbers 1s ease-in-out infinite;
            animation-delay: calc(var(--i) * 0.1s);
        }
    }

    .height {
        height: 50px;
    }
}

@keyframes animation-numbers {
    0%, 100% {
        top: 0;
    }
    50% {
        top: -30px;
    }
}

</style>