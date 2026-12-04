package dev.propulsionteam.computed.graph;

public interface World {
    World NONE = new World() {
        @Override
        public int signalIn(int side) {
            return 0;
        }

        @Override
        public void signalOut(int side, int level) {}
    };

    int signalIn(int side);

    void signalOut(int side, int level);
}
