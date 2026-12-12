<template>
    <h2 class="writer" :style="`--ff: ${fontFamily};`" :class="{'animate': animate}">
        <span v-for="letter, i in letters" :key="i" :style="`--i: ${i};`" :class="{'space': letter == ' '}">{{ letter }}</span>
    </h2>
</template>

<script scoped>
export default {
    name: "PrintingText",
    props: {
        text: {
            type: String,
            required: true
        },
        animate: {
            type: Boolean,
            required: false,
            default: false,
        },
        writeTime: {
            type: Number,
            required: false,
            default: 100,
        },
        fontFamily: {
            type: String,
            required: false,
            default: 'Rubik Spray Paint',
        },
    },
    data() {
        return {
            letters: [],
        }
    },
    mounted() {
        var letters = this.text.split('');
        var i = 0;
        for (let letter of letters) {
            setTimeout(() => {
                this.letters.push(letter);
            }, this.writeTime * i);
            i++;
        }
    }
}
</script>

<style lang="scss" scoped>
@import url('https://fonts.googleapis.com/css2?family=Rubik+Spray+Paint&display=swap');

.writer {
    margin-top: 70px;

    > * {
        display: inline-block;
        font-size: 50px;
        font-family: var(--ff);

        &.space {
            width: 20px;
        }

        &.animate {
            animation: animation-letters 1s ease-in-out infinite;
            animation-delay: calc(var(--i) * 0.1s);
        }
    }
}

@keyframes animation-letters {
    0%, 100% {
        transform: scale(1);
    }
    50% {
        transform: scale(1.2);
    }
}
</style>