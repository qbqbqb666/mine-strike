package dev.minestrike.bots;

enum AttackIntent {
    GROUP,SPLIT,MIDDLE,OTHER,SLOW;

    static AttackIntent draw(int roll){
        return roll<45?GROUP:roll<65?SPLIT:roll<80?MIDDLE:roll<95?OTHER:SLOW;
    }
    static boolean rotate(int pressure,int alternative,double currentCost,double otherCost,
                          long remaining,int travel,boolean committed){
        if(committed||remaining<=travel+130)return false;
        return pressure>=2&&pressure>alternative&&otherCost-currentCost<pressure*24
            ||pressure>alternative&&otherCost+18<currentCost;
    }
}
